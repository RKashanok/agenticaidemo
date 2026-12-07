package com.agenticai.agenticaidemo.controller;

import java.util.List;
import java.util.Map;

import org.springframework.ai.chroma.vectorstore.ChromaVectorStore;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.agenticai.agenticaidemo.service.UniversalDocumentLoader;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestController
@RequestMapping("/ai/chroma")
public class ChromaDbController {

    private final ChromaVectorStore chromaVectorStore;
    private final UniversalDocumentLoader documentLoader;

    public ChromaDbController(ChromaVectorStore vectorStore, UniversalDocumentLoader documentLoader) {
        this.chromaVectorStore = vectorStore;
        this.documentLoader = documentLoader;
    }

    /**
     * Ingests the wine reviews on demand. Deliberately an endpoint rather than a
     * {@code @PostConstruct}: embedding 7,500 rows takes a while, costs money, and
     * would
     * make the whole application fail to start on any data problem.
     *
     * <p>
     * Safe to call more than once: {@code force=false} skips the work when the
     * store
     * already holds documents.
     */
    @PostMapping("/ingest")
    public Map<String, Object> ingest(
            @RequestParam(value = "file", defaultValue = "wine_reviews.csv") String file,
            @RequestParam(value = "force", defaultValue = "false") boolean force) {

        if (!force && !isStoreEmpty()) {
            return Map.of("status", "skipped", "reason", "store already contains documents");
        }

        Resource resource = new ClassPathResource(file);
        List<Document> documents = documentLoader.getDocuments(resource);
        int currentCunk = 0;
        int startIndex = 0;
        int lastIndex = 0;
        while (lastIndex < documents.size()) {
            startIndex = currentCunk * 100;
            lastIndex = Math.min(documents.size(), startIndex + 100);

            List<Document> chunk = documents.subList(startIndex, lastIndex);

            log.info(
                    "inserting chunk from: " + startIndex + " to: " + lastIndex + ". Chunk number: " + currentCunk + 1);
            this.chromaVectorStore.accept(chunk);
            currentCunk++;
        }

        log.info("Ingested {} documents from {}", documents.size(), file);
        return Map.of("status", "ingested", "documents", documents.size(), "file", file);
    }

    @GetMapping
    public List<Document> query(@RequestParam(value = "message", defaultValue = "tasty wine") String message) {
        log.info("fetching data for request message: " + message);
        List<Document> searchResult = this.chromaVectorStore.similaritySearch(
                SearchRequest.builder()
                        .query(message)
                        .topK(3)
                        .build());
        return searchResult;
    }

    @GetMapping("/meta")
    public List<Document> queryWithMeta(
            @RequestParam(value = "search_query", defaultValue = "tasty wine") String message,
            @RequestParam(value = "meta_query", defaultValue = "Grizzly Peak") String metaQuery) {

        log.info("fetching data for request query: " + metaQuery);

        List<Document> result = this.chromaVectorStore.similaritySearch(
                SearchRequest.builder()
                        .query(message)
                        .topK(3)
                        .filterExpression("title == '" + metaQuery.replaceAll("[\"']", "") + "'")
                        .build());

        return result;
    }

    private boolean isStoreEmpty() {
        return this.chromaVectorStore.similaritySearch(
                SearchRequest.builder()
                        .query("wine")
                        .topK(1)
                        .build())
                .isEmpty();
    }
}
