package com.ansh.tai.service.impl;

import com.ansh.tai.domain.ChunkHit;
import com.ansh.tai.domain.MessageSource;
import com.ansh.tai.domain.entity.*;
import com.ansh.tai.exception.ConversationNotFoundException;
import com.ansh.tai.processing.ChatModelService;
import com.ansh.tai.processing.EmbeddingService;
import com.ansh.tai.repository.ChatMessageRepository;
import com.ansh.tai.repository.ConversationRepository;
import com.ansh.tai.repository.DocumentChunkRepository;
import com.ansh.tai.repository.DocumentRepository;
import com.ansh.tai.service.ChatService;
import org.springframework.stereotype.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class ChatServiceImpl implements ChatService {
    private static final Logger log = LoggerFactory.getLogger(ChatServiceImpl.class);
    private static final int HISTORY_LIMIT = 20;
    private static final int MAX_TOKENS = 1500;
    private static final int TOP_K = 12;
    private static final double MIN_SIMILARITY = 0.35;
    private static final int MAX_PAGES = 6;
    private static final Pattern CITATION = Pattern.compile("\\[(\\d+)]");
    private static final Pattern PAGE_PHRASE = Pattern.compile(
            "\\b(?:pages?|slides?|pgs?\\.?|pp?\\.)\\s*(\\d{1,4}(?:\\s*(?:-|–|to|through|,|and|&)\\s*\\d{1,4})*)",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern PAGE_PART = Pattern.compile(
            "(\\d{1,4})(?:\\s*(?:-|–|to|through)\\s*(\\d{1,4}))?");
    private static final int MAX_EXPLICIT_PAGES = 8;
    private static String normalize(String s) {
        return s.toLowerCase().replaceAll("\\.(pdf|pptx)$", "").replaceAll("[^a-z0-9]+", " ").strip();
    }
    private static final Set<String> NAME_STOPWORDS =
            Set.of("the", "of", "a", "an", "and", "to", "in", "for", "on", "copy");
    private static final Pattern THIS_PAGE = Pattern.compile(
            "\\b(this|current|the open)\\s+(page|slide)\\b|\\bhere\\b|\\bthis (diagram|figure|table|part|section)\\b",
            Pattern.CASE_INSENSITIVE);


    private record PageSource(UUID documentId, String fileName, int pageNumber, String content) {}
    private record Cited(String answer, List<MessageSource> sources) {}

    private final ConversationRepository conversationRepo;
    private final ChatMessageRepository messageRepo;
    private final ChatModelService model;
    private final EmbeddingService embeddings;
    private final DocumentChunkRepository chunkRepo;
    private final DocumentRepository docRepo;

    public ChatServiceImpl(ConversationRepository conversationRepo,
                           ChatMessageRepository messageRepo,
                           ChatModelService model, EmbeddingService emb, DocumentChunkRepository chunk, DocumentRepository docRepo) {
        this.conversationRepo = conversationRepo;
        this.messageRepo = messageRepo;
        this.model = model;
        this.embeddings = emb;
        this.chunkRepo = chunk;
        this.docRepo = docRepo;
    }

    @Override
    public List<ChatMessage> listMessages(UUID conversationId) {
        if (!conversationRepo.existsById(conversationId)) throw new ConversationNotFoundException(conversationId);
        return messageRepo.findByConversation_IdOrderByCreatedAtAsc(conversationId);
    }

    private static Set<String> nameTokens(String s) {
        String n = normalize(s);
        Set<String> out = new HashSet<>(Arrays.asList(n.split(" ")));
        out.addAll(Arrays.asList(n.replaceAll("([a-z]+) (\\d+)", "$1$2").split(" ")));
        out.removeIf(t -> t.length() < 2 || NAME_STOPWORDS.contains(t));
        return out;
    }

    private Optional<Document> matchDocument(UUID courseId, String question, List<ChunkHit> rawHits) {
        Set<String> q = nameTokens(question);
        Set<UUID> inSearch = rawHits.stream().map(ChunkHit::documentId).collect(Collectors.toSet());

        Document best = null;
        double bestScore = 0;
        for (Document d : docRepo.findByCourseIdAndStatus(courseId, DocStatus.READY)) {
            Set<String> name = nameTokens(d.getFileName());
            if (name.isEmpty()) continue;
            double score = (double) name.stream().filter(q::contains).count() / name.size();
            boolean better = score > bestScore
                    || (score == bestScore && best != null && inSearch.contains(d.getId()) && !inSearch.contains(best.getId()));
            if (better) { best = d; bestScore = score; }
        }
        return bestScore >= 0.5 ? Optional.of(best) : Optional.empty();
    }

    @Override
    public ChatMessage[] send(UUID conversationId, String content, UUID activeDocId, Integer activePage) {
        Conversation conv = conversationRepo.findById(conversationId)
                .orElseThrow(() -> new ConversationNotFoundException(conversationId));
        UUID courseId = conv.getCourse().getId();

        List<ChunkHit> rawHits = retrieve(courseId, content);
        List<ChunkHit> searchHits = rawHits.stream()
                .filter(h -> h.similarity() >= MIN_SIMILARITY).toList();
        ExplicitPages explicit = explicitPages(courseId, content, rawHits, activeDocId, activePage);

        List<ChunkHit> combined = new ArrayList<>(explicit.hits());
        combined.addAll(searchHits);
        int explicitCount = (int) explicit.hits().stream().map(ChunkHit::pageNumber).distinct().count();
        List<PageSource> pages = groupByPage(combined, Math.max(MAX_PAGES, explicitCount + 2));

        List<ChatTurn> turns = buildHistory(conversationId);
        turns.add(new ChatTurn("user", content));

        String raw = model.complete(buildSystemPrompt(pages, explicit.note()), turns, MAX_TOKENS);
        Cited cited = resolveCitations(raw, pages);

        List<UUID> documentIds = cited.sources().stream().map(MessageSource::documentId).distinct().toList();
        Instant now = Instant.now();
        ChatMessage user = new ChatMessage(null, conv, "user", content, new ArrayList<>(), now);
        ChatMessage assistant = new ChatMessage(null, conv, "assistant", cited.answer(),
                new ArrayList<>(documentIds), now.plusMillis(1));
        assistant.setSources(new ArrayList<>(cited.sources()));
        List<ChatMessage> saved = messageRepo.saveAll(List.of(user, assistant));

        conv.setUpdatedAt(Instant.now());
        conversationRepo.save(conv);

        return new ChatMessage[]{ saved.get(0), saved.get(1) };
    }

    private List<ChunkHit> retrieve(UUID courseId, String question) {
        float[] q = embeddings.embedQuery(question);
        List<ChunkHit> hits = chunkRepo.search(courseId, q, TOP_K);

        log.info("Retrieval for \"{}\":", question);
        for (ChunkHit h : hits) {
            log.info("  {}  {} p.{}  {}",
                    String.format("%.3f", h.similarity()),
                    h.fileName(),
                    h.pageNumber(),
                    h.similarity() >= MIN_SIMILARITY ? "KEPT" : "dropped");
        }

        return hits.stream()
                .filter(h -> h.similarity() >= MIN_SIMILARITY)
                .toList();

    }

    private List<PageSource> groupByPage(List<ChunkHit> hits, int limit) {
        Map<String, List<ChunkHit>> byPage = new LinkedHashMap<>();
        for (ChunkHit h : hits) {
            byPage.computeIfAbsent(h.documentId() + ":" + h.pageNumber(), k -> new ArrayList<>()).add(h);
        }
        return byPage.values().stream()
                .map(chunks -> {
                    ChunkHit first = chunks.getFirst();
                    String text = chunks.stream()
                            .sorted(Comparator.comparingInt(ChunkHit::chunkIndex))
                            .map(ChunkHit::content)
                            .collect(Collectors.joining("\n"));
                    return new PageSource(first.documentId(), first.fileName(), first.pageNumber(), text);
                })
                .limit(limit)
                .toList();
    }

    private List<ChatTurn> buildHistory(UUID conversationId) {
        List<ChatMessage> all = messageRepo.findByConversation_IdOrderByCreatedAtAsc(conversationId);
        List<ChatMessage> recent = all.subList(Math.max(0, all.size() - HISTORY_LIMIT), all.size());
        List<ChatTurn> turns = new ArrayList<>();
        for (ChatMessage m : recent) {
            if (turns.isEmpty() && !"user".equals(m.getRole())) continue;
            turns.add(new ChatTurn(m.getRole(), CITATION.matcher(m.getContent()).replaceAll("")));
        }
        return turns;
    }

    private String buildSystemPrompt(List<PageSource> pages, String note) {
        StringBuilder materials = new StringBuilder();
        for (int i = 0; i < pages.size(); i++) {
            PageSource p = pages.get(i);
            materials.append("[%d] %s, page %d\n%s\n\n".formatted(i + 1, p.fileName(), p.pageNumber(), p.content()));
        }
        return """
            You are TAI, a study assistant for a university course.
            Answer ONLY from the course materials below. Each source is one page of a course document.
            Cite every claim with the source number in square brackets, like [1] or [2].
            If the materials don't cover the question, say so plainly and don't answer from outside knowledge.
            Students often type quickly; interpret typos and shorthand charitably using the page content.
            Be clear and concise, and explain things the way a good TA would.
            
            Sources are retrieved fresh for each question, so earlier answers in this conversation
            were based on different pages. Don't re-check or correct earlier answers against the
            current sources, and only use these source numbers for the current answer.
            %s
            <course_materials>
            %s
            </course_materials>
            """.formatted(note, pages.isEmpty() ? "(no relevant course materials were found)" : materials);
    }
    private Cited resolveCitations(String answer, List<PageSource> pages) {
        Map<Integer, Integer> renumber = new LinkedHashMap<>();
        Matcher m = CITATION.matcher(answer);
        while (m.find()) {
            int n = Integer.parseInt(m.group(1));
            if (n >= 1 && n <= pages.size()) renumber.putIfAbsent(n, renumber.size() + 1);
        }
        String text = CITATION.matcher(answer).replaceAll(r -> {
            Integer mapped = renumber.get(Integer.parseInt(r.group(1)));
            return mapped == null ? "" : "[" + mapped + "]";
        });
        List<MessageSource> sources = renumber.keySet().stream()
                .map(n -> pages.get(n - 1))
                .map(p -> new MessageSource(p.documentId(), p.fileName(), p.pageNumber()))
                .toList();
        return new Cited(text, sources);
    }
    private static List<Integer> parsePageNumbers(String question) {
        Set<Integer> pages = new LinkedHashSet<>();
        Matcher phrase = PAGE_PHRASE.matcher(question);
        while (phrase.find()) {
            Matcher part = PAGE_PART.matcher(phrase.group(1));
            while (part.find()) {
                int from = Integer.parseInt(part.group(1));
                int to = part.group(2) == null ? from : Integer.parseInt(part.group(2));
                if (to < from) { int t = from; from = to; to = t; }
                for (int p = from; p <= to && pages.size() <= MAX_EXPLICIT_PAGES; p++) pages.add(p);
            }
        }
        return new ArrayList<>(pages);
    }

    private record ExplicitPages(List<ChunkHit> hits, String note) {
        static final ExplicitPages NONE = new ExplicitPages(List.of(), "");
    }

    private ExplicitPages explicitPages(UUID courseId, String question, List<ChunkHit> rawHits,
                                        UUID activeDocId, Integer activePage) {
        Optional<Document> active = (activeDocId == null || activePage == null) ? Optional.empty()
                : docRepo.findByCourseIdAndStatus(courseId, DocStatus.READY).stream()
                .filter(d -> d.getId().equals(activeDocId)).findFirst();

        List<Integer> requested = parsePageNumbers(question);
        boolean deictic = requested.isEmpty() && active.isPresent() && THIS_PAGE.matcher(question).find();
        if (deictic) requested = List.of(activePage);
        if (requested.isEmpty()) return ExplicitPages.NONE;

        Optional<Document> named = deictic ? active : matchDocument(courseId, question, rawHits);
        UUID documentId = named.map(Document::getId)
                .or(() -> active.map(Document::getId))   // "explain page 5" defaults to the open doc
                .orElse(rawHits.isEmpty() ? null : rawHits.getFirst().documentId());
        if (documentId == null) {
            return new ExplicitPages(List.of(),
                    "The student asked about specific pages but didn't name a document you could find. Ask which document they mean.");
        }

        boolean truncated = requested.size() > MAX_EXPLICIT_PAGES;
        List<Integer> wanted = requested.subList(0, Math.min(requested.size(), MAX_EXPLICIT_PAGES));
        int pageCount = chunkRepo.countPages(documentId);

        List<ChunkHit> hits = new ArrayList<>();
        List<Integer> missing = new ArrayList<>();
        String fileName = null;
        for (int page : wanted) {
            List<ChunkHit> pageHits = page > pageCount ? List.of() : chunkRepo.findPage(documentId, page);
            if (pageHits.isEmpty()) missing.add(page);
            else { hits.addAll(pageHits); fileName = pageHits.getFirst().fileName(); }
        }
        if (fileName == null) fileName = named.map(Document::getFileName).orElse("that document");

        StringBuilder note = new StringBuilder("The student asked about pages ")
                .append(wanted).append(" of ").append(fileName)
                .append(" (it has ").append(pageCount).append(" pages).");
        if (deictic) note.append(" The student is currently viewing this page, so \"this page\" or \"this slide\" refers to it.");
        if (!missing.isEmpty()) note.append(" No content exists for pages ").append(missing)
                .append(", so say so instead of guessing.");
        if (truncated) note.append(" They asked for more pages than can be covered at once; explain these first and tell them to ask about the rest next.");
        return new ExplicitPages(hits, note.toString());
    }
}
