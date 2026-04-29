package com.gwam.viewpoints.core.configuration;

import lombok.Getter;
import org.osgi.service.component.annotations.Activate;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.ConfigurationPolicy;
import org.osgi.service.component.annotations.Modified;
import org.osgi.service.metatype.annotations.AttributeDefinition;
import org.osgi.service.metatype.annotations.Designate;
import org.osgi.service.metatype.annotations.ObjectClassDefinition;

@Component(
    name = "Open AI Configuration",
    service = OpenAIConfig.class,
    immediate = true,
    configurationPid = "com.gwam.viewpoints.core.configuration.OpenAIConfig",
    configurationPolicy = ConfigurationPolicy.OPTIONAL
)
@Designate(ocd = OpenAIConfig.Config.class)
@Getter
public class OpenAIConfig {

    @ObjectClassDefinition(name = "OpenAI Configuration")
    public @interface Config {
        @AttributeDefinition(name = "End Point")
        String endPoint();

        @AttributeDefinition(name = "Client ID")
        String clientId();

        @AttributeDefinition(name = "Client Secret")
        String clientSecret();

        @AttributeDefinition(name = "API Version")
        String apiVersion();

        @AttributeDefinition(name = "Token Endpoint")
        String tokenEndpoint();

        @AttributeDefinition(name = "Model")
        String model();

        @AttributeDefinition(name = "Blacklist")
        String[] blacklist();

        @AttributeDefinition(name = "Scope")
        String scope();
    }

    private String endPoint;
    private String clientId;
    private String clientSecret;
    private String apiVersion;
    private String tokenEndpoint;
    private String model;
    private String[] blacklist;
    private String scope;

    @Activate
    @Modified
    protected void activate(Config config) {
        this.endPoint = config.endPoint();
        this.clientId = config.clientId();
        this.clientSecret = config.clientSecret();
        this.apiVersion = config.apiVersion();
        this.tokenEndpoint = config.tokenEndpoint();
        this.model = config.model();
        this.blacklist = config.blacklist();
        this.scope = config.scope();
    }
}
