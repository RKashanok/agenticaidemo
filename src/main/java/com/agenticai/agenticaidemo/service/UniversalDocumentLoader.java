package com.agenticai.agenticaidemo.service;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.ai.document.Document;
import org.springframework.ai.reader.tika.TikaDocumentReader;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

/**
 * Loads a resource into Spring AI {@link Document}s, choosing the reader by file type.
 *
 * <p>
 * CSV is parsed row-by-row so each review becomes its own document with its columns as
 * metadata (Tika would otherwise collapse the whole file into one oversized document,
 * which {@code TokenCountBatchingStrategy} rejects). Everything else goes through Tika.
 * The result is then chunked so no document breaks the embedding model's input limit.
 */
@Service
public class UniversalDocumentLoader {

    /** Chunk size in tokens; well under the ~7.3k effective per-document cap. */
    private static final int CHUNK_SIZE = 500;

    /** Chroma/OpenAI reject floats in metadata values, so rows carry strings only. */
    private static final String SOURCE_FILENAME = "source_filename";
    private static final String INGESTION_TIMESTAMP = "ingestion_timestamp";

    private final TokenTextSplitter splitter = TokenTextSplitter.builder()
            .withChunkSize(CHUNK_SIZE)
            .withMinChunkSizeChars(100)
            .withKeepSeparator(true)
            .build();

    public List<Document> getDocuments(Resource resource) {
        String filename = resource.getFilename();
        List<Document> documents = isCsv(filename) ? readCsv(resource) : readWithTika(resource);

        documents.forEach(doc -> {
            doc.getMetadata().put(SOURCE_FILENAME, filename);
            doc.getMetadata().put(INGESTION_TIMESTAMP, System.currentTimeMillis());
        });

        return this.splitter.apply(documents);
    }

    private static boolean isCsv(String filename) {
        return filename != null && filename.toLowerCase().endsWith(".csv");
    }

    private List<Document> readWithTika(Resource resource) {
        return new TikaDocumentReader(resource).get();
    }

    /**
     * One document per record. The text is the concatenation of the non-empty columns
     * present in the row, so nothing of the review is lost from the embedding, while
     * every column also survives as metadata for filtered search.
     */
    private List<Document> readCsv(Resource resource) {
        // The header is read as data rather than via CSVFormat#setHeader(): the sample
        // file has an unnamed leading index column ("",description,title) and commons-csv
        // rejects a blank header name.
        CSVFormat format = CSVFormat.DEFAULT.builder()
                .setIgnoreEmptyLines(true)
                .get();

        try (Reader reader = new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8);
                CSVParser parser = CSVParser.parse(reader, format)) {

            List<CSVRecord> records = parser.getRecords();
            if (records.isEmpty()) {
                return List.of();
            }

            List<String> headers = resolveHeaders(records.get(0));

            List<Document> documents = new ArrayList<>();
            for (CSVRecord record : records.subList(1, records.size())) {
                Map<String, Object> metadata = new LinkedHashMap<>();
                List<String> parts = new ArrayList<>();

                for (int i = 0; i < Math.min(headers.size(), record.size()); i++) {
                    String value = record.get(i);
                    if (value == null || value.isBlank()) {
                        continue;
                    }
                    metadata.put(headers.get(i), value);
                    parts.add(value);
                }

                if (parts.isEmpty()) {
                    continue;
                }
                documents.add(new Document(String.join("\n", parts), metadata));
            }
            return documents;
        }
        catch (IOException e) {
            throw new UncheckedIOException("Failed to read CSV resource: " + resource, e);
        }
    }

    /** Header names, with blank ones replaced by their 1-based position. */
    private static List<String> resolveHeaders(CSVRecord headerRecord) {
        List<String> headers = new ArrayList<>();
        for (int i = 0; i < headerRecord.size(); i++) {
            String name = headerRecord.get(i);
            headers.add((name == null || name.isBlank()) ? "column_" + (i + 1) : name.trim());
        }
        return headers;
    }
}
