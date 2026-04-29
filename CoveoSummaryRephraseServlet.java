package com.gwam.viewpoints.core.servlets;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gwam.viewpoints.core.configuration.OpenAIPromptConfig;
import com.gwam.viewpoints.core.service.PromptGenerationService;
import org.apache.commons.lang3.StringUtils;
import org.apache.sling.api.SlingHttpServletRequest;
import org.apache.sling.api.SlingHttpServletResponse;
import org.apache.sling.api.servlets.SlingAllMethodsServlet;
import org.apache.sling.servlets.annotations.SlingServletPaths;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.servlet.Servlet;
import java.io.BufferedReader;
import java.io.IOException;
import java.util.*;

/**
 * Endpoint: /bin/gwam/viewpoints/rephrase-summaries
 *
 * Recommended behavior (stable, verbatim FE objects):
 * - Request: { "query": "...", "summaries": [{ "aiTitle": "...", "description": "..." }, ...] }
 *   (also supports legacy { "searchKeyword": "...", ... })
 *
 * - OpenAI is asked to:
 *   1) filter which items are relevant to the query
 *   2) return relevantIndexes ONLY
 *   3) generate ONE combined rephrasedSummary based ONLY on relevant items
 *
 * Expected AI JSON output:
 * {
 *   "relevantIndexes":[0,3,4],
 *   "rephrasedSummary":"..."
 * }
 *
 * Response to FE:
 * - filteredSummaries: [ {aiTitle, description}, ... ]  (built by servlet from request using indexes)
 * - rephrasedSummary: "..."
 * - relevantIndexes: [...]
 */
@Component(service = Servlet.class, immediate = true)
@SlingServletPaths(value = "/bin/gwam/viewpoints/rephrase-summaries") // TODO : Needs to be replaced with resource based servlet
public class CoveoSummaryRephraseServlet extends SlingAllMethodsServlet {

    private static final Logger log = LoggerFactory.getLogger(CoveoSummaryRephraseServlet.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();

    public static final String ERROR_MESSAGE_BAD_REQUEST =
            "Invalid request. Please provide a valid query/searchKeyword and a list of summaries.";
    public static final String ERROR_MESSAGE_INTERNAL =
            "Unable to process summaries. Critical error reported while processing the request. Please check code logs.";
    public static final String ERROR_MESSAGE_PROMPT_NOT_CONFIGURED =
            "Prompt template is not configured. Please configure filterAndGenerateCombinedSummary in OpenAIPromptConfig.";

    @Reference
    private PromptGenerationService aiService;

    @Reference
    private OpenAIPromptConfig promptConfig;

    @Override
    protected void doPost(SlingHttpServletRequest request, SlingHttpServletResponse response) {
        final long start = System.currentTimeMillis();
        final String reqId = java.util.UUID.randomUUID().toString();

        log.info("[{}] CoveoSummaryRephraseServlet POST hit. pathInfo={}, requestURI={}, userId={}, remoteAddr={}, contentType={}, characterEncoding={}",
                reqId,
                safe(() -> request.getPathInfo()),
                safe(() -> request.getRequestURI()),
                safe(() -> request.getResourceResolver().getUserID()),
                safe(() -> request.getRemoteAddr()),
                safe(() -> request.getContentType()),
                safe(() -> request.getCharacterEncoding())
        );

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        try {
            // Helpful for CSRF/auth debugging (do not dump all headers in production)
            log.info("[{}] Headers: Origin={}, Referer={}, CSRF-Token={}, AuthorizationPresent={}, CookiePresent={}",
                    reqId,
                    request.getHeader("Origin"),
                    request.getHeader("Referer"),
                    request.getHeader("CSRF-Token"),
                    StringUtils.isNotBlank(request.getHeader("Authorization")),
                    StringUtils.isNotBlank(request.getHeader("Cookie"))
            );

            String requestBody = readRequestBody(request);
            log.info("[{}] Request body length={}", reqId, requestBody != null ? requestBody.length() : 0);
            log.debug("[{}] Request body received: {}", reqId, requestBody);

            if (StringUtils.isBlank(requestBody)) {
                log.warn("[{}] Empty request body", reqId);
                writeJson(response, buildErrorResponse(reqId, ERROR_MESSAGE_BAD_REQUEST), SlingHttpServletResponse.SC_BAD_REQUEST);
                return;
            }

            Map<String, Object> requestMap = MAPPER.readValue(requestBody, Map.class);

            // Prefer "query"; fallback to legacy "searchKeyword"
            String query = asString(requestMap.get("query"));
            if (StringUtils.isBlank(query)) {
                query = asString(requestMap.get("searchKeyword"));
            }
            query = StringUtils.trimToEmpty(query);

            // NEW: summaries are objects: [{aiTitle, description}, ...]
            List<SummaryItem> summaries = castToSummaryItems(requestMap.get("summaries"));

            log.info("[{}] Parsed request: query='{}', summariesCount={}",
                    reqId, query, summaries != null ? summaries.size() : 0);

            if (StringUtils.isBlank(query) || summaries == null || summaries.isEmpty()) {
                log.warn("[{}] Invalid input - query/searchKeyword blank or summaries invalid", reqId);
                writeJson(response, buildErrorResponse(reqId, ERROR_MESSAGE_BAD_REQUEST), SlingHttpServletResponse.SC_BAD_REQUEST);
                return;
            }

            // Use prompt that returns only relevantIndexes + rephrasedSummary
            String promptTemplate = promptConfig.getPromptFilterAndGenerateCombinedSummary();
            log.info("[{}] Prompt (filterAndGenerateCombinedSummary) configured? {}", reqId, StringUtils.isNotBlank(promptTemplate));
            log.debug("[{}] Prompt template length={}", reqId, promptTemplate != null ? promptTemplate.length() : 0);

            if (StringUtils.isBlank(promptTemplate)) {
                log.error("[{}] filterAndGenerateCombinedSummary prompt template is not configured.", reqId);
                writeJson(response, buildErrorResponse(reqId, ERROR_MESSAGE_PROMPT_NOT_CONFIGURED),
                        SlingHttpServletResponse.SC_INTERNAL_SERVER_ERROR);
                return;
            }

            // Build ONE input content string for OpenAI (injected into {content})
            String combinedContent = buildCombinedContent(query, summaries);
            log.debug("[{}] [FILTER+COMBINED] Combined input content:\n{}", reqId, combinedContent);

            // Single OpenAI call
            StringBuilder aiRaw = aiService.generatePrompt(combinedContent, promptTemplate);
            String aiText = aiRaw != null ? aiRaw.toString() : "";
            log.debug("[{}] [FILTER+COMBINED] AI raw response:\n{}", reqId, aiText);

            // Clean and parse JSON
            String cleanedJson = cleanAIOutputForJson(aiText);
            CombinedSummaryAiResponse parsed = parseAiJson(cleanedJson, reqId);

            // Build filteredSummaries verbatim from request using relevantIndexes
            List<SummaryItem> filteredSummaries = buildFilteredSummariesFromIndexes(summaries, parsed.relevantIndexes);

            // Response expected by FE:
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("status", "SUCCESS");
            out.put("timestamp", System.currentTimeMillis());
            out.put("requestId", reqId);
            out.put("message", "Filtered summaries and combined rephrased summary generated successfully.");
            out.put("query", query);

            out.put("filteredSummaries", filteredSummaries);
            out.put("rephrasedSummary", StringUtils.defaultString(parsed.rephrasedSummary));
            out.put("relevantIndexes", parsed.relevantIndexes != null ? parsed.relevantIndexes : Collections.emptyList());

            log.info("[{}] Returning filteredCount={} durationMs={}",
                    reqId,
                    filteredSummaries != null ? filteredSummaries.size() : 0,
                    (System.currentTimeMillis() - start));

            writeJson(response, out, SlingHttpServletResponse.SC_OK);

        } catch (Exception e) {
            log.error("[{}] Error processing request. durationMs={}", reqId, (System.currentTimeMillis() - start), e);
            writeJson(response, buildErrorResponse(reqId, ERROR_MESSAGE_INTERNAL),
                    SlingHttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
    }

    /**
     * AI input format passed into {content}.
     * We index items so the model can return relevantIndexes reliably.
     * We include BOTH aiTitle and description so filtering/rephrasing is correct.
     */
    private String buildCombinedContent(String query, List<SummaryItem> summaries) {
        StringBuilder sb = new StringBuilder();
        sb.append("QUERY: ").append(query).append("\n\n");
        sb.append("SUMMARIES:\n");
        for (int i = 0; i < summaries.size(); i++) {
            SummaryItem s = summaries.get(i);

            String title = s.aiTitle != null ? s.aiTitle.replaceAll("\\s+", " ").trim() : "";
            String desc = s.description != null ? s.description.replaceAll("\\s+", " ").trim() : "";

            sb.append("[").append(i).append("]\n");
            sb.append("aiTitle: ").append(title).append("\n");
            sb.append("description: ").append(desc).append("\n");
        }
        return sb.toString().trim();
    }

    private CombinedSummaryAiResponse parseAiJson(String cleanedJson, String reqId) throws IOException {
        try {
            CombinedSummaryAiResponse parsed = MAPPER.readValue(cleanedJson, CombinedSummaryAiResponse.class);
            if (parsed == null) {
                parsed = new CombinedSummaryAiResponse();
            }
            if (parsed.relevantIndexes == null) {
                parsed.relevantIndexes = new ArrayList<>();
            }
            if (parsed.rephrasedSummary == null) {
                parsed.rephrasedSummary = "";
            }
            return parsed;
        } catch (Exception ex) {
            log.error("[{}] Failed to parse AI JSON. cleanedJson={}", reqId, cleanedJson, ex);
            throw ex;
        }
    }

    private List<SummaryItem> buildFilteredSummariesFromIndexes(List<SummaryItem> all, List<Integer> indexes) {
        if (all == null || indexes == null) {
            return Collections.emptyList();
        }
        List<SummaryItem> out = new ArrayList<>();
        for (Integer idx : indexes) {
            if (idx == null) continue;
            if (idx < 0 || idx >= all.size()) continue;
            out.add(all.get(idx)); // verbatim original object
        }
        return out;
    }

    private String readRequestBody(SlingHttpServletRequest request) throws IOException {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = request.getReader()) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
        }
        return sb.toString();
    }

    /**
     * Clean AI output that should be JSON.
     * Removes code fences if the model returns them.
     */
    private String cleanAIOutputForJson(String output) {
        if (StringUtils.isBlank(output)) {
            return StringUtils.EMPTY;
        }
        String cleaned = output;
        cleaned = cleaned.replaceAll("```json\\s*", "");
        cleaned = cleaned.replaceAll("```\\s*", "");
        cleaned = StringUtils.strip(cleaned, "\"");
        cleaned = StringUtils.strip(cleaned, "'");
        return cleaned.trim();
    }

    private void writeJson(SlingHttpServletResponse response, Map<String, Object> body, int status) {
        try {
            response.setStatus(status);
            response.setContentType("application/json");
            response.setCharacterEncoding("UTF-8");
            MAPPER.writeValue(response.getWriter(), body);
        } catch (Exception e) {
            throw new RuntimeException("Error writing response output", e);
        }
    }

    private Map<String, Object> buildErrorResponse(String reqId, String message) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("status", "FAILURE");
        out.put("timestamp", System.currentTimeMillis());
        out.put("requestId", reqId);
        out.put("message", message);
        return out;
    }

    private String asString(Object o) {
        return o == null ? "" : String.valueOf(o);
    }

    /**
     * Parse FE summaries: [{ "aiTitle": "...", "description": "..." }, ...]
     */
    private List<SummaryItem> castToSummaryItems(Object o) {
        if (o == null || !(o instanceof List)) {
            return null;
        }
        List<?> raw = (List<?>) o;
        List<SummaryItem> out = new ArrayList<>();

        for (Object item : raw) {
            if (!(item instanceof Map)) {
                continue;
            }
            Map<?, ?> m = (Map<?, ?>) item;

            SummaryItem si = new SummaryItem();
            si.aiTitle = StringUtils.trimToEmpty(asString(m.get("aiTitle")));
            si.description = StringUtils.trimToEmpty(asString(m.get("description")));

            // ignore empty entries
            if (StringUtils.isAllBlank(si.aiTitle, si.description)) {
                continue;
            }
            out.add(si);
        }
        return out;
    }

    private String safe(java.util.concurrent.Callable<String> c) {
        try {
            return c.call();
        } catch (Exception e) {
            return "<n/a>";
        }
    }

    /**
     * FE summary item
     */
    public static class SummaryItem {
        public String aiTitle;
        public String description;
    }

    /**
     * Expected AI JSON:
     * {
     *   "relevantIndexes":[0,3,4],
     *   "rephrasedSummary":"..."
     * }
     */
    public static class CombinedSummaryAiResponse {
        public List<Integer> relevantIndexes;
        public String rephrasedSummary;
    }
}