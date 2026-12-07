# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project

A Spring Boot + Spring AI demo exposing an LLM chat endpoint. The Maven artifact is `agenticaidemo` but the application name in `application.properties` is `spring-ai-demo`.

## Commands

```bash
./mvnw spring-boot:run                 # run the app (port 8080)
./mvnw test                            # run all tests
./mvnw test -Dtest=AgenticaidemoApplicationTests#contextLoads   # single test
./mvnw package                         # build the jar
./mvnw -q compile                      # compile only, fast feedback
```

Requires JDK 25 (toolchain is set to `java.version=25`) and an `OPENAI_API_KEY` environment variable — the app fails to start without it because `spring.ai.openai.api-key=${OPENAI_API_KEY}` is resolved at startup.

## Architecture

- `AgenticaidemoApplication` — standard `@SpringBootApplication` entry point.
- `controller/SimpleChatController` — `@RestController`; builds a `ChatClient` from the auto-configured `ChatClient.Builder` in its constructor, attaching a `SessionMemoryAdvisor` as a default advisor. Exposes `GET /ai/chat?message=...&conversationId=...` and returns the raw model content string.
- `config/ContextConfig` — intended to define Spring AI session/memory beans (e.g. a `SessionService`) consumed by the session advisor.
- `application.properties` — OpenAI model config (`gpt-4o-mini` chat, `text-embedding-3-small` embeddings) plus TRACE/DEBUG logging for `org.springframework.ai` (useful when debugging advisor/prompt flow; drop to INFO for normal runs).

Data flow: request → `SimpleChatController` → `ChatClient` (with session memory advisor) → OpenAI via Spring AI → plain-text response. Conversation continuity is expected to come from the `spring-ai-session-advisor` module keyed on `conversationId`.

## Things to know

- **The source does not currently compile.** `ContextConfig.openAiSessionService()` ends with `return new SeccionSe` (truncated/misspelled) and imports a nonexistent `java.beans.BeanProperty`. `SimpleChatController` passes `null` to `SessionMemoryAdvisor.builder(...)` and imports unused advisors. Fix these before trusting any build output; the `target/` classes are from a partially-successful earlier compile.
- Spring AI 2.1.0 APIs are recent and evolved quickly — verify advisor/session class names and builder signatures against the actual dependency jars (`~/.m2/repository/org/springframework/ai/`) rather than relying on memory. `HELP.md` links to the relevant reference docs.
- No git repository is initialized in this directory.
