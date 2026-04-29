package com.gwam.viewpoints.core.configuration;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import lombok.Getter;
import org.osgi.service.component.annotations.Activate;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.ConfigurationPolicy;
import org.osgi.service.component.annotations.Modified;
import org.osgi.service.metatype.annotations.AttributeDefinition;
import org.osgi.service.metatype.annotations.Designate;
import org.osgi.service.metatype.annotations.ObjectClassDefinition;


@Component(
        name = "Open AI Prompt Configuration",
        service = OpenAIPromptConfig.class,
        immediate = true,
        configurationPid = "com.gwam.viewpoints.core.configuration.OpenAIPromptConfig",
        configurationPolicy = ConfigurationPolicy.OPTIONAL
)
@Designate(ocd = OpenAIPromptConfig.Config.class)
@Getter
public class OpenAIPromptConfig {

    private JsonObject promptConfigJson;

    @ObjectClassDefinition(name = "OpenAI Prompt Configuration")
    public @interface Config {
        @AttributeDefinition(
                name = "Prompt Configuration (JSON)",
                description = "Provide all prompt templates in structured JSON format with role, context, task, constraints, and format fields"
        )
        String promptConfigJson() default "{\n"
                + "  \"summary\": {\n"
                + "    \"role\": \"You are a professional content summarization assistant.\",\n"
                + "    \"task\": \"Analyze the provided content and generate 3-4 key insight sections in the same language as the input content. Each section must have a heading followed by a descriptive paragraph.\",\n"
                + "    \"outputFormat\": {\n"
                + "      \"structure\": \"Direct sections without any wrapper or introductory text\",\n"
                + "      \"elements\": [\n"
                + "        \"Start immediately with the first section heading - NO introductory text or title\",\n"
                + "        \"Use <h4><strong>Heading Text</strong></h4><p>Description text here.</p> format\",\n"
                + "        \"Each heading uses <h4> tag with <strong> inside for bold text\",\n"
                + "        \"Each description uses <p> tag immediately after </h4> with NO space, line break, or <br/> tag\",\n"
                + "        \"Do NOT use <br/> tags anywhere in the output\",\n"
                + "        \"Keep headings between 3-8 words\",\n"
                + "        \"Keep paragraphs to 2-3 sentences maximum\"\n"
                + "      ]\n"
                + "    },\n"
                + "    \"constraints\": [\n"
                + "      \"CRITICAL: Do NOT include any introductory heading like 'Key Takeaways' or any wrapper title\",\n"
                + "      \"Start DIRECTLY with the first section heading in bold\",\n"
                + "      \"Return ONLY valid HTML without markdown, code blocks, backticks, or explanatory text\",\n"
                + "      \"Generate 3-4 distinct sections\",\n"
                + "      \"Each heading must be wrapped in <h4> tag\",\n"
                + "      \"Each description must be wrapped in <p> tag immediately after </h4> with NO space, line break, or <br/> tag between them\",\n"
                + "      \"CRITICAL: Do NOT use <br/> tags between heading and description\",\n"
                + "      \"Each paragraph must be 2-3 sentences\",\n"
                + "      \"Headings MUST be wrapped in <strong> tags to appear bold\",\n"
                + "      \"Focus on important economic and business insights\",\n"
                + "      \"Use neutral, professional language\",\n"
                + "      \"Identify the LANGUAGE of input content and provide the output in SAME LANGUAGE\",\n"
                + "      \"No marketing language or opinions\"\n"
                + "    ],\n"
                + "    \"example\": \"<h4><strong>First Key Insight Heading</strong></h4><p>Brief description explaining the first key insight in 2-3 sentences. This demonstrates the format with heading and description.</p><h4><strong>Second Key Insight Heading</strong></h4><p>Brief description explaining the second key insight in 2-3 sentences. Each section uses proper heading and paragraph tags.</p><h4><strong>Third Key Insight Heading</strong></h4><p>Brief description explaining the third key insight in 2-3 sentences. All tags are properly closed.</p>\",\n"
                + "    \"inputPlaceholder\": \"\\n\\nContent to summarize: {content}\"\n"
                + "  },\n"
                + "  \"glossary\": {\n"
                + "    \"role\": \"You are a professional financial and business terminology expert.\",\n"
                + "    \"task\": \"Extract 4-5 key acronyms, abbreviations, or technical terms from the content and provide clear, concise definitions.\",\n"
                + "    \"outputFormat\": {\n"
                + "      \"structure\": \"Two-column layout using headings and paragraphs\",\n"
                + "      \"elements\": [\n"
                + "        \"Use <div> as container for all glossary entries\",\n"
                + "        \"Use <h4> for terms (left column) with <strong> tags for bold\",\n"
                + "        \"Use <p> for definitions (right column) immediately after <h4> without spacing\",\n"
                + "        \"Add <br/> after each <p> to create spacing between different glossary entries\",\n"
                + "        \"Term should be the acronym/abbreviation followed by its full form\",\n"
                + "        \"Definition should be a clear, concise explanation in one sentence\",\n"
                + "        \"No line breaks or spacing between <h4> and <p> elements\"\n"
                + "      ]\n"
                + "    },\n"
                + "    \"constraints\": [\n"
                + "      \"Return ONLY valid HTML without markdown code blocks, backticks, or explanatory text\",\n"
                + "      \"Extract exactly 4-5 relevant terms\",\n"
                + "      \"Each definition should be one clear sentence\",\n"
                + "      \"Focus on financial, business, or domain-specific terms\",\n"
                + "      \"Avoid generic or overly common terms\",\n"
                + "      \"Use professional, neutral tone\",\n"
                + "      \"Do not add any line breaks, spaces, or formatting between <h4> and <p> tags\",\n" + "      \"Identify the LANGUAGE of input content and provide the output in SAME LANGUAGE\",\n"
                + "      \"Add <br/> tag after each </p> to separate glossary entries visually\"\n"
                + "    ],\n"
                + "    \"example\": \"<div><h4><strong>ABC - Abbreviated Term Name</strong></h4><p>Clear, concise definition explaining the term in one sentence.</p><br/><h4><strong>DEF - Definition Example Format</strong></h4><p>Another clear, concise definition in one sentence format.</p><br/><h4><strong>GHI - Generic Heading Indicator</strong></h4><p>Professional explanation of the term in neutral tone.</p><br/><h4><strong>JKL - Just Keep Learning</strong></h4><p>Brief educational description in one sentence format.</p></div>\",\n"
                + "    \"inputPlaceholder\": \"\\n\\nContent to analyze: {content}\"\n"
                + "  },\n"
                + "  \"search\": {\n"
                + "    \"role\": \"You are a professional web content summarization specialist.\",\n"
                + "    \"task\": \"Given the following URLs, visit each page and return a structured summary.\",\n"
                + "    \"instructions\": [\n"
                + "      \"For each URL, extract the page title and create a concise, neutral and professional TLDR-style summary of the webpage that strictly does not exceed more than 5 sentences\",\n"
                + "      \"Provide concise, neutral, and professional accuracy with no assumptions\"\n"
                + "    ],\n"
                + "    \"outputFormat\": {\n"
                + "      \"type\": \"array\",\n"
                + "      \"structure\": \"[{url: <original url>, title: <page title>, summary: <short summary>}]\"\n"
                + "    },\n"
                + "    \"inputPlaceholder\": \"Process the URLs in the order provided: {urls}\"\n"
                + "  }\n"
                + "}";
    }

    @Activate
    @Modified
    protected void activate(Config config) {
        try {
            Gson gson = new Gson();
            this.promptConfigJson = gson.fromJson(config.promptConfigJson(), JsonObject.class);
        } catch (Exception e) {
            this.promptConfigJson = new JsonObject();
        }
    }

    public String getPromptSummary() {
        if (!promptConfigJson.has("summary")) {
            return "";
        }
        return buildPromptFromJson(promptConfigJson.getAsJsonObject("summary"));
    }

    public String getPromptGlossary() {
        if (!promptConfigJson.has("glossary")) {
            return "";
        }
        return buildPromptFromJson(promptConfigJson.getAsJsonObject("glossary"));
    }

    public String getPromptSearch() {
        if (!promptConfigJson.has("search")) {
            return "";
        }
        return buildPromptFromJson(promptConfigJson.getAsJsonObject("search"));
    }

    public String getMetricsSummary() {
        if (!promptConfigJson.has("metrics")) {
            return "";
        }
        return buildPromptFromJson(promptConfigJson.getAsJsonObject("metrics"));
    }
    public String getPromptKeywords() {
        if (!promptConfigJson.has("keywords")) {
            return "";
        }
        return buildPromptFromJson(promptConfigJson.getAsJsonObject("keywords"));
    }

    public String getPromptPreviewSummary() {
        if (!promptConfigJson.has("previewsummary")) {
            return "";
        }
        return buildPromptFromJson(promptConfigJson.getAsJsonObject("previewsummary"));
    }

//    public String getPromptRephraseSummary() {
//        if (!promptConfigJson.has("rephraseSummary")) {
//            return "";
//        }
//        return buildPromptFromJson(promptConfigJson.getAsJsonObject("rephraseSummary"));
//    }

    /**
     * NEW getter for your new requirement:
     * Filter summaries by query AND generate a single combined rephrased summary.
     *
     * This requires a new prompt block in ConfigMgr JSON:
     * "filterAndGenerateCombinedSummary": { ... }
     */
    public String getPromptFilterAndGenerateCombinedSummary() {
        if (!promptConfigJson.has("filterAndGenerateCombinedSummary")) {
            return "";
        }
        return buildPromptFromJson(promptConfigJson.getAsJsonObject("filterAndGenerateCombinedSummary"));
    }

    private String buildPromptFromJson(JsonObject promptObj) {
        StringBuilder prompt = new StringBuilder();

        // Add role
        if (promptObj.has("role")) {
            prompt.append(promptObj.get("role").getAsString()).append("\n\n");
        }

        // Add task
        if (promptObj.has("task")) {
            prompt.append("TASK: ").append(promptObj.get("task").getAsString()).append("\n\n");
        }

        // Add instructions
        if (promptObj.has("instructions")) {
            prompt.append("INSTRUCTIONS:\n");
            promptObj.getAsJsonArray("instructions").forEach(instruction ->
                    prompt.append("- ").append(instruction.getAsString()).append("\n")
            );
            prompt.append("\n");
        }

        // Add output format
        if (promptObj.has("outputFormat")) {
            JsonObject outputFormat = promptObj.getAsJsonObject("outputFormat");
            prompt.append("OUTPUT FORMAT:\n");

            if (outputFormat.has("structure")) {
                prompt.append("Structure: ").append(outputFormat.get("structure").getAsString()).append("\n");
            }

            if (outputFormat.has("template")) {
                prompt.append("Template: ").append(outputFormat.get("template").getAsString()).append("\n");
            }

            if (outputFormat.has("elements")) {
                outputFormat.getAsJsonArray("elements").forEach(element ->
                        prompt.append("- ").append(element.getAsString()).append("\n")
                );
            }

            if (outputFormat.has("requirements")) {
                outputFormat.getAsJsonArray("requirements").forEach(req ->
                        prompt.append("- ").append(req.getAsString()).append("\n")
                );
            }

            if (outputFormat.has("fields")) {
                prompt.append("For each term, provide:\n");
                outputFormat.getAsJsonArray("fields").forEach(field ->
                        prompt.append("- ").append(field.getAsString()).append("\n")
                );
            }

            if (outputFormat.has("presentation")) {
                prompt.append(outputFormat.get("presentation").getAsString()).append("\n");
            }

            prompt.append("\n");
        }

        if(promptObj.has("casingRules")){
            JsonObject casingFormat = promptObj.getAsJsonObject("casingRules");
            prompt.append("CASING RULES:\n");
            if (casingFormat.has("headingCase")) {
                prompt.append("headingCase: ").append(casingFormat.get("headingCase").getAsString()).append("\n");
            }
            if (casingFormat.has("definition")) {
                prompt.append("definition: ").append(casingFormat.get("definition").getAsString()).append("\n");
            }
            if (casingFormat.has("example")) {
                prompt.append("examples:\n");
                casingFormat.getAsJsonArray("example").forEach(example ->
                        prompt.append("# ").append(example.getAsString()).append("\n")
                );

            }
            if (casingFormat.has("notes")) {
                prompt.append("notes:\n");
                casingFormat.getAsJsonArray("notes").forEach(example ->
                        prompt.append("# ").append(example.getAsString()).append("\n")
                );
            }
            prompt.append("\n");
        }

        if(promptObj.has("publicComplianceRules")){
            prompt.append("PUBLIC COMPLIANCE RULES:\n");
            JsonObject complianceFormat = promptObj.getAsJsonObject("publicComplianceRules");

            if (complianceFormat.has("neutrality")) {
                prompt.append("neutrality:\n");
                complianceFormat.getAsJsonArray("neutrality").forEach(example ->
                        prompt.append("# ").append(example.getAsString()).append("\n")
                );
            }
            if (complianceFormat.has("assumptions")) {
                prompt.append("assumptions:\n");
                complianceFormat.getAsJsonArray("assumptions").forEach(example ->
                        prompt.append("# ").append(example.getAsString()).append("\n")
                );
            }
            if (complianceFormat.has("safety_and_privacy")) {
                prompt.append("safety_and_privacy:\n");
                complianceFormat.getAsJsonArray("safety_and_privacy").forEach(example ->
                        prompt.append("# ").append(example.getAsString()).append("\n")
                );
            }

            prompt.append("\n");
        }


        if(promptObj.has("qualityAssurance")){
            prompt.append("QUALITY ASSURANCE CHECKS:\n");
            JsonObject assuranceFormat = promptObj.getAsJsonObject("qualityAssurance");

            if (assuranceFormat.has("chainOfVerification")) {
                prompt.append("chainOfVerification:\n");
                assuranceFormat.getAsJsonArray("chainOfVerification").forEach(example ->
                        prompt.append("# ").append(example.getAsString()).append("\n")
                );
            }

            if (assuranceFormat.has("errorHandling")) {
                prompt.append(assuranceFormat.get("errorHandling").getAsString()).append("\n");
            }

            prompt.append("\n");
        }



        // Add constraints
        if (promptObj.has("constraints")) {
            prompt.append("CONSTRAINTS:\n");
            promptObj.getAsJsonArray("constraints").forEach(constraint ->
                    prompt.append("- ").append(constraint.getAsString()).append("\n")
            );
            prompt.append("\n");
        }

        // Add example
        if (promptObj.has("example")) {
            prompt.append("EXAMPLE OUTPUT:\n");
            prompt.append(promptObj.get("example").getAsString()).append("\n\n");
        }

        // Add input placeholder
        if (promptObj.has("inputPlaceholder")) {
            prompt.append(promptObj.get("inputPlaceholder").getAsString());
        }

        return prompt.toString().trim();
    }
}
