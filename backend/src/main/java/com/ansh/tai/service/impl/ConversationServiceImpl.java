package com.ansh.tai.service.impl;

import com.ansh.tai.domain.entity.Conversation;
import com.ansh.tai.domain.entity.Course;
import com.ansh.tai.exception.ConversationNotFoundException;
import com.ansh.tai.exception.CourseNotFoundException;
import com.ansh.tai.repository.ConversationRepository;
import com.ansh.tai.repository.CourseRepository;
import com.ansh.tai.service.ConversationService;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class ConversationServiceImpl implements ConversationService {
    private final ConversationRepository repo;
    private final CourseRepository courseRepo;

    public ConversationServiceImpl(ConversationRepository repo, CourseRepository courseRepo) {
        this.repo = repo;
        this.courseRepo = courseRepo;
    }

    @Override
    public List<Conversation> listConversations(UUID courseId) {
        return repo.findByCourse_IdOrderByUpdatedAtDesc(courseId);
    }

    @Override
    public Conversation createConversation(UUID courseId, String title) {
        Course course = courseRepo.findById(courseId)
                .orElseThrow(() -> new CourseNotFoundException(courseId));
        Instant now = Instant.now();
        return repo.save(new Conversation(null, course, cleanTitle(title), now, now));
    }

    @Override
    public Conversation renameConversation(UUID id, String title) {
        Conversation conv = repo.findById(id).orElseThrow(() -> new ConversationNotFoundException(id));
        conv.setTitle(cleanTitle(title));
        return repo.save(conv);
    }

    @Override
    public void deleteConversation(UUID id) {
        if (!repo.existsById(id)) throw new ConversationNotFoundException(id);
        repo.deleteById(id);
    }

    private static String cleanTitle(String title) {
        if (title == null || title.isBlank()) return "New Chat";
        String t = title.strip();
        return t.length() > 100 ? t.substring(0, 100) : t;
    }
}
