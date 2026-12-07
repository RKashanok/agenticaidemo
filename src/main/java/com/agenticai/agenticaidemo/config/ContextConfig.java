package com.agenticai.agenticaidemo.config;

import java.util.List;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chroma.vectorstore.ChromaApi;
import org.springframework.ai.chroma.vectorstore.ChromaVectorStore;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.ollama.OllamaChatModel;
import org.springframework.ai.ollama.OllamaEmbeddingModel;
import org.springframework.ai.session.DefaultSessionService;
import org.springframework.ai.session.InMemorySessionRepository;
import org.springframework.ai.session.SessionRepository;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.session.advisor.SessionAdvisors;
import org.springframework.ai.session.compaction.ChatModelSummarizer;
import org.springframework.ai.session.compaction.TurnCountTrigger;
import org.springframework.ai.session.compaction.WindowCompactionStrategy;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.mongodb.atlas.MongoDBAtlasVectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.data.mongodb.MongoDatabaseFactory;
import org.springframework.data.mongodb.core.MongoTemplate;

@Configuration
public class ContextConfig {

        @Bean
        public SessionRepository sessionRepository() {
                return InMemorySessionRepository.builder()
                                .build();
        }

        @Bean
        public SessionService openAiSessionService(SessionRepository sessionRepository) {
                return DefaultSessionService.builder()
                                .sessionRepository(sessionRepository)
                                .build();
        }

        @Bean
        @Primary 
        public ChatClient ollamaAiChatClient(OllamaChatModel model, SessionService sessionService) {
                return ChatClient.builder(model)
                                .defaultAdvisors(SessionAdvisors
                                                .builder(sessionService)
                                                .compaction(new TurnCountTrigger(10),
                                                                WindowCompactionStrategy.builder()
                                                                                .summarizer(ChatModelSummarizer
                                                                                                .builder(model).build())
                                                                                .lastEvents(20)
                                                                                .build())
                                                .build())
                                .build();
        }

        @Bean
        public MongoDBAtlasVectorStore mongoVectorStore(MongoTemplate template, OllamaEmbeddingModel model,
                        @Value("${spring.ai.vectorstore.mongodb.collection-name}") String collection,
                        @Value("${spring.ai.vectorstore.mongodb.index-name}") String index,
                        @Value("${spring.ai.vectorstore.mongodb.path-name}") String path,
                        @Value("${spring.ai.vectorstore.mongodb.metadata-fields-to-filter:}") List<String> filterFields) {
                var builder = MongoDBAtlasVectorStore.builder(template, model)
                                .collectionName(collection)
                                .vectorIndexName(index)
                                .pathName(path)
                                .initializeSchema(true);

                if (!filterFields.isEmpty()) {
                        builder.metadataFieldsToFilter(filterFields);
                }
                return builder.build();
        }

        @Bean
        public ChromaVectorStore chromaVectorStore(ChromaApi api, EmbeddingModel model,
                        @Value("${spring.ai.vectorstore.chroma.tenant-name}") String tenant,
                        @Value("${spring.ai.vectorstore.chroma.database-name}") String database,
                        @Value("${spring.ai.vectorstore.chroma.collection-name}") String collection) {
                return ChromaVectorStore.builder(api, model)
                                .tenantName(tenant)
                                .databaseName(database)
                                .collectionName(collection)
                                .build();
        }
}
