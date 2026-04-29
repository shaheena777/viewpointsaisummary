package com.gwam.viewpoints.core.servlets;

import com.day.cq.wcm.api.Page;
import com.day.cq.wcm.api.PageManager;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gwam.viewpoints.core.configuration.OpenAIPromptConfig;
import com.gwam.viewpoints.core.service.PromptGenerationService;
import org.apache.commons.lang3.StringUtils;
import org.apache.sling.api.SlingHttpServletRequest;
import org.apache.sling.api.SlingHttpServletResponse;
import org.apache.sling.api.resource.Resource;
import org.apache.sling.api.resource.ResourceResolver;
import org.apache.sling.api.resource.ValueMap;
import org.apache.sling.api.servlets.HttpConstants;
import org.apache.sling.api.servlets.SlingAllMethodsServlet;
import org.apache.sling.servlets.annotations.SlingServletPaths;
import org.apache.sling.servlets.annotations.SlingServletResourceTypes;
import org.osgi.service.component.annotations.*;
import com.gwam.viewpoints.core.utils.ResourcesTypes;

import javax.servlet.Servlet;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;



@Component(service = Servlet.class,
        immediate = true)
@SlingServletResourceTypes(
        resourceTypes = {OpenAIKeywordandSummaryServlet.SMART_KEYWORDS_RESOURCE_TYPE,ResourcesTypes.VIEWPOINT_PAGE_V1,ResourcesTypes.VIEWPOINT_PAGE_V2,ResourcesTypes.VIEWPOINT_PAGE_V3},
        selectors = {OpenAIKeywordandSummaryServlet.KEYWORDS_SELECTOR, OpenAIKeywordandSummaryServlet.SUMMARY_SELECTOR},
        extensions = OpenAIKeywordandSummaryServlet.JSON_EXTENSION,
        methods = HttpConstants.METHOD_GET
)
public class OpenAIKeywordandSummaryServlet extends SlingAllMethodsServlet {
    public static final String SMART_KEYWORDS_RESOURCE_TYPE = "gwam_viewpoints/components/smartKeywords/v1/smartKeywords";
    public static final String KEYWORDS_SELECTOR = "keywords";
    public static final String SUMMARY_SELECTOR = "previewsummary";
    public static final String JSON_EXTENSION = "json";
    public static final String ERROR_MESSAGE_404 = "Unable to generate keywords, insights content or Page manager not found.";
    public static final String ERROR_MESSAGE = "Unable to generate keywords, Critical error reported while processing the request. Please check code logs";

    public final String[] excludedResourceTypes = new String[]{SMART_KEYWORDS_RESOURCE_TYPE};

    @Reference
    private PromptGenerationService aiService;

    @Reference
    private OpenAIPromptConfig promptConfig;

    @Activate
    @Modified
    protected void activate() {

    }

    @Deactivate
    protected void deactivate() {

    }

    private StringBuffer getInsightsContent (Resource resource, ResourceResolver resolver){
            StringBuffer insightsContent = new StringBuffer();
        PageManager pageManager = resolver.adaptTo(PageManager.class);

        if (pageManager != null && resource != null) {
            Page insightsPage  = pageManager.getContainingPage(resource);
            Resource childResource = insightsPage.getContentResource("mainParagraph");
            if (childResource != null) {
                for (Resource child : childResource.getChildren()) {
                    if(!Arrays.asList(excludedResourceTypes).contains(child.getResourceType())){
                        ValueMap vm = child.adaptTo(ValueMap.class);
                        if (vm!= null && (vm.containsKey("text") || vm.containsKey("jcr:title"))) {
                            String text = vm.get("text", String.class);
                            String title = vm.get("jcr:title", String.class);
                            if (StringUtils.isNotBlank(text)) {
                                insightsContent.append(text).append("\n");
                            }
                            if (StringUtils.isNotBlank(title)) {
                                insightsContent.append(title).append("\n");
                            }
                        }
                    }
                }
            }
        }
        return insightsContent;
    }
     private String getCurrentSummary(Resource resource, String property) {
         if (resource != null) {
             ValueMap valueMap = resource.adaptTo(ValueMap.class);
             if (valueMap != null  && valueMap.containsKey(property)) {
                 return valueMap.get(property, String.class);
             }
         }
         return StringUtils.EMPTY;
     }

    @Override
    public void doGet(SlingHttpServletRequest request, SlingHttpServletResponse response)  {
        response.setContentType(request.getResponseContentType());
        ResourceResolver resolver = request.getResourceResolver();
        Resource resource = request.getResource();
        String selector = request.getRequestPathInfo().getSelectors().length > 0 ? request.getRequestPathInfo().getSelectors()[0] : "";
        try {
            if(StringUtils.isNotBlank(selector)){
                    String methodName = "get" + StringUtils.capitalize(selector);
                    Method method = this.getClass().getDeclaredMethod(methodName, SlingHttpServletRequest.class, Resource.class, ResourceResolver.class);
                    method.setAccessible(true);
                    String generatedContent = (String) method.invoke(this, request, resource, resolver);
                    if (StringUtils.isNotBlank(generatedContent)) {
                        createResponseOutput(response, generatedContent, SlingHttpServletResponse.SC_OK);
                    }
                    else {
                        createResponseOutput(response, ERROR_MESSAGE_404, SlingHttpServletResponse.SC_NOT_FOUND);
                    }
            }
        } catch (Exception e) {
            createResponseOutput(response, ERROR_MESSAGE,SlingHttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            throw new RuntimeException(e);
        }

    }
    private String getKeywords(SlingHttpServletRequest request,Resource resource,ResourceResolver resolver){
        StringBuffer sourceContent = getInsightsContent(resource, resolver);
        if(StringUtils.isNotBlank(sourceContent.toString())) {
            StringBuilder generatedKeywords = aiService.generatePrompt(sourceContent.toString(), promptConfig.getPromptKeywords());
            return cleanAIOutput(generatedKeywords.toString());
        }
        return StringUtils.EMPTY;
    }
    // GWAMWBC-2768: Reusing the same method to generate both keywords and summary as the source content and prompt are different based on the selector only
    private String getPreviewsummary(SlingHttpServletRequest request,Resource resource,ResourceResolver resolver){
        StringBuffer sourceContent = getInsightsContent(resource, resolver);
        if(StringUtils.isNotBlank(sourceContent.toString())) {
            StringBuilder generatedPreviewSummary = aiService.generatePrompt(sourceContent.toString(), promptConfig.getPromptPreviewSummary());
            return cleanAIOutput(generatedPreviewSummary.toString());
        }
        return StringUtils.EMPTY;
    }

    /**
     * Cleans AI output by removing markdown code blocks, extra quotes, and unwanted text
     */
    private String cleanAIOutput(String output) {
        if (StringUtils.isBlank(output)) {
            return StringUtils.EMPTY;
        }

        String cleaned = output.replaceAll("```html\\s*", "").replaceAll("```\\s*", "");
        cleaned = StringUtils.strip(cleaned, "\"");
        cleaned = StringUtils.strip(cleaned, "'");
        cleaned = cleaned.trim();
        cleaned = cleaned.replaceAll("(?i)^(here is|here's|certainly[!,]?|sure[!,]?)\\s*[:-]?\\s*", "");
        cleaned = cleaned.replaceAll("(?i)^\\s*<h[1-6]>\\s*key\\s+takeaways?\\s*</h[1-6]>\\s*", "");
        cleaned = cleaned.replaceAll("(?i)^\\s*<p>\\s*<strong>\\s*key\\s+takeaways?\\s*</strong>\\s*</p>\\s*", "");
        cleaned = cleaned.replaceAll("(?i)^\\s*key\\s+takeaways?\\s*[:\\-]?\\s*", "");

        return cleaned;
    }

    private StringBuffer getContent(Resource resource, String propertyName, ResourceResolver resolver) {
        StringBuffer content = new StringBuffer();
        if (resource != null) {
            ValueMap valueMap = resource.adaptTo(ValueMap.class);
            if (valueMap != null  && valueMap.containsKey(propertyName)) {
                content.append(valueMap.get(propertyName, String.class));
            }else{
                content = getInsightsContent(resource, resolver);
            }
        }else{
            content = getInsightsContent(resource, resolver);
        }
        return content;
    }

    private void createResponseOutput(SlingHttpServletResponse response, String message,int statusCode) {
        Map<String, Object> returnResponse = new HashMap<>();
        String status = statusCode != 200 ?"FAILURE" : "SUCCESS";
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.setStatus(statusCode);
        returnResponse.put("status", status);
        returnResponse.put("timestamp", System.currentTimeMillis());
        returnResponse.put("message", message);
        try {
            ObjectMapper mapper = new ObjectMapper();
            mapper.writeValue(response.getWriter(), returnResponse);
        } catch (Exception e) {
            throw new RuntimeException("Error writing response output", e);
        }
    }
}
