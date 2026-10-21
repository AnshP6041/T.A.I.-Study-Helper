package com.ansh.tai.processing;

import com.ansh.tai.configuration.AnthropicProperties;
import com.ansh.tai.domain.extraction.ExtractedPage;
import com.ansh.tai.extraction.impl.PdfExtractor;
import com.ansh.tai.processing.impl.ClaudeVisionService;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.Semaphore;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class VisionPdfManualTest {

    private static final Path FILE   = Path.of("src/test/resources/samples/Week9-mdp.pdf");
    private static final Path OUTPUT = Path.of("target/vision-output/Week9-mdp");

    private record PageReport(ExtractedPage page, String mode, String visionOutput, long millis) {}

    @Test
    void describeEveryVisualPage() throws Exception {
        String key = System.getenv("ANTHROPIC_API_KEY");
        assumeTrue(key != null && !key.isBlank(), "Set ANTHROPIC_API_KEY to run this test");
        assumeTrue(Files.exists(FILE), "Put the PDF at " + FILE.toAbsolutePath());

        List<ExtractedPage> pages = new PdfExtractor().extract(Files.readAllBytes(FILE));
        assertFalse(pages.isEmpty(), "No pages extracted");

        VisionService vision = new ClaudeVisionService(new AnthropicProperties(key, "claude-sonnet-5-5"));
        Semaphore limit = new Semaphore(8);

        List<PageReport> reports = new ArrayList<>();
        try (var exec = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<PageReport>> futures = pages.stream()
                    .map(p -> exec.submit(() -> runPage(vision, limit, p)))
                    .toList();
            for (Future<PageReport> f : futures) reports.add(f.get());
        }

        Files.createDirectories(OUTPUT);
        StringBuilder md = new StringBuilder();
        long described = reports.stream().filter(r -> r.mode().equals("describe")).count();
        long transcribed = reports.stream().filter(r -> r.mode().equals("transcribe")).count();
        long skipped = reports.stream().filter(r -> r.mode().equals("skipped")).count();
        md.append("# Week9-mdp.pdf: vision output\n\n")
                .append("%d pages: %d transcribed (math), %d described (visual), %d skipped (text only)%n%n"
                        .formatted(pages.size(), transcribed, described, skipped));

        for (PageReport r : reports) {
            ExtractedPage p = r.page();
            Files.write(OUTPUT.resolve(p.pageNumber() + ".png"), p.pageImagePng());

            md.append("---\n\n## Page ").append(p.pageNumber())
                    .append("  [").append(r.mode().toUpperCase()).append("]");
            if (r.millis() > 0) md.append("  (").append(r.millis()).append(" ms)");
            md.append("\n\n![page ").append(p.pageNumber()).append("](").append(p.pageNumber()).append(".png)\n\n");

            md.append("**Extracted text:**\n\n```\n")
                    .append(p.text() == null || p.text().isBlank() ? "(none)" : p.text())
                    .append("\n```\n\n");

            if (r.visionOutput() != null) {
                md.append("**Vision output:**\n\n").append(r.visionOutput()).append("\n\n");
            } else if (r.mode().equals("describe")) {
                md.append("**Vision output:** NONE (model found nothing beyond the text)\n\n");
            }
        }

        Path report = OUTPUT.resolve("report.md");
        Files.writeString(report, md);
        System.out.println(md);
        System.out.println("Report written to: " + report.toAbsolutePath());
    }

    private PageReport runPage(VisionService vision, Semaphore limit, ExtractedPage p) throws InterruptedException {
        if (!p.likelyVisual()) {
            return new PageReport(p, "skipped", null, 0);
        }
        limit.acquire();
        try {
            long start = System.currentTimeMillis();
            String out = p.hasMath()
                    ? vision.transcribe(p.pageImagePng(), p.equationImages(), p.text(), !p.tables().isEmpty())
                    : vision.describe(p.pageImagePng(), p.text());
            return new PageReport(p, p.hasMath() ? "transcribe" : "describe", out, System.currentTimeMillis() - start);
        } finally {
            limit.release();
        }
    }
}