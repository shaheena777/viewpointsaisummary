package com.gwam.viewpoints.core.service;

import com.gwam.viewpoints.core.configuration.OpenAIConfig;
import org.apache.commons.lang3.StringEscapeUtils;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.entity.StringEntity;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.apache.http.util.EntityUtils;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;

@Component(
        name ="Open AI Prompt Generation Service for Insights",
        service = PromptGenerationService.class)

public class PromptGenerationService {

    private static final Logger log = LoggerFactory.getLogger(PromptGenerationService.class);

    @Reference
    private OpenAIConfig openAIConfig;

    private String cachedAccessToken;
    private Instant tokenExpirationTime;

    public String generatePrompt(String[] keywords, String promptTemplate) {
        try {
            String accessToken = getAccessToken();
            String endpoint = openAIConfig.getEndPoint();
            String apiVersion = openAIConfig.getApiVersion();
            String model = openAIConfig.getModel();

            String fullUrl = endpoint + "?api-version=" + apiVersion;
            log.debug("Hitting endpoint: {}", fullUrl);

            try (CloseableHttpClient httpClient = HttpClients.createDefault()) {
                HttpPost httpPost = new HttpPost(endpoint + "?api-version=" + apiVersion);

                httpPost.setHeader("Content-Type", "application/json");
                httpPost.setHeader("Authorization", "Bearer " + accessToken);

                String prompt = createPrompt(keywords, promptTemplate);

                JSONObject requestBody = new JSONObject();
                requestBody.put("model", model);
                requestBody.put("messages", new JSONArray().put(new JSONObject().put("role", "user").put("content", prompt)));
                requestBody.put("max_tokens", 2000);
                requestBody.put("n", 1);
                requestBody.put("temperature", 0.7);

                StringEntity entity = new StringEntity(requestBody.toString());
                httpPost.setEntity(entity);

                log.debug("Request Body: {}", requestBody.toString());
                log.debug("Request Headers: {}", httpPost.getAllHeaders());

                try (CloseableHttpResponse response = httpClient.execute(httpPost)) {
                    String responseBody = EntityUtils.toString(response.getEntity());
                    log.debug("Response Status: {}", response.getStatusLine());
                    log.debug("API Response: {}", responseBody);

                    JSONObject responseJson = new JSONObject(responseBody);

                    if (!responseJson.has("choices")) {
                        log.error("API response does not contain 'choices': {}", responseBody);
                        return "";
                    }

                    return responseJson.getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content");
                }
            }
        } catch (Exception e) {
            log.error("Error generating description: {}", e.getMessage(), e);
            return "";
        }
    }

    public StringBuilder generatePrompt(String content, String promptTemplate) {
       StringBuilder sb = new StringBuilder();
        try {
            String accessToken = getAccessToken();
            String endpoint = openAIConfig.getEndPoint();
            String apiVersion = openAIConfig.getApiVersion();
            String model = openAIConfig.getModel();

            String fullUrl = endpoint + "?api-version=" + apiVersion;
            log.debug("Hitting endpoint: {}", fullUrl);


            try (CloseableHttpClient httpClient = HttpClients.createDefault()) {
                HttpPost httpPost = new HttpPost(endpoint + "?api-version=" + apiVersion);

                httpPost.setHeader("Content-Type", "application/json");
                httpPost.setHeader("Authorization", "Bearer " + accessToken);

                String prompt = createPrompt(content, promptTemplate);
                prompt = StringEscapeUtils.escapeHtml4(prompt);
               // String prompt = "what is the capital of india";

                JSONObject requestBody = new JSONObject();
                requestBody.put("model", model);
                requestBody.put("messages", new JSONArray().put(new JSONObject().put("role", "user").put("content", prompt)));
                requestBody.put("n", 1);
                if(model.equals("gpt-4o")){
                    requestBody.put("max_tokens", 2000);
                    requestBody.put("temperature", 0.7);
                }


                StringEntity entity = new StringEntity(requestBody.toString());
                httpPost.setEntity(entity);

                log.debug("Request Body: {}", requestBody.toString());
                log.debug("Request Headers: {}", httpPost.getAllHeaders());

                try (CloseableHttpResponse response = httpClient.execute(httpPost)) {
                    String responseBody = EntityUtils.toString(response.getEntity());
                    log.debug("Response Status: {}", response.getStatusLine());
                    log.debug("API Response: {}", responseBody);

                    JSONObject responseJson = new JSONObject(responseBody);

                    if (!responseJson.has("choices")) {
                        log.error("API response does not contain 'choices': {}", responseBody);
                        return new StringBuilder();
                    }

                   return sb.append(responseJson.getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content"));
                }
            }
        } catch (Exception e) {
            log.error("Error generating description: {}", e.getMessage(), e);
            return new StringBuilder();
        }
    }

    private synchronized String getAccessToken() throws Exception {
        String clientId = openAIConfig.getClientId();
        String clientSecret = openAIConfig.getClientSecret();
        String tokenEndpoint = openAIConfig.getTokenEndpoint();
        String scope = openAIConfig.getScope();

        // Check for null values
        if (clientId == null || clientSecret == null || tokenEndpoint == null) {
            throw new IllegalArgumentException("Client ID, Client Secret, and Token Endpoint must not be null");
        }

        if (cachedAccessToken == null || Instant.now().isAfter(tokenExpirationTime)) {
            try (CloseableHttpClient httpClient = HttpClients.createDefault()){
                HttpPost httpPost = new HttpPost(tokenEndpoint);

                httpPost.setHeader("Content-Type", "application/x-www-form-urlencoded");

                String body = "grant_type=client_credentials&client_id=" + clientId + "&client_secret=" + clientSecret + "&scope=" + scope;
                StringEntity entity = new StringEntity(body);
                httpPost.setEntity(entity);

                try (CloseableHttpResponse response = httpClient.execute(httpPost)) {
                    String responseBody = EntityUtils.toString(response.getEntity());

                    JSONObject responseJson = new JSONObject(responseBody);
                    if (!responseJson.has("access_token")) {
                        throw new JSONException("access_token not found in the response");
                    }

                    cachedAccessToken = responseJson.getString("access_token");
                    int expiresIn = responseJson.getInt("expires_in");
                    tokenExpirationTime = Instant.now().plusSeconds(expiresIn - 60); // Subtract 60 seconds to ensure the token is refreshed before it expires

                }
            } catch (Exception e) {
                log.error("Error generating accesstoken: {}", e.getMessage(), e);
                
            }

        }
        return cachedAccessToken;
    }

    private String createPrompt(String[] keywords, String promptTemplate) {
        return promptTemplate.replace("{content}", String.join(", ", keywords));
    }

    private String createPrompt(String content, String promptTemplate) {
        return promptTemplate.replace("{content}", content);
    }
}
