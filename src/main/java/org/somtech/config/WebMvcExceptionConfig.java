package org.somtech.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.web.accept.ContentNegotiationManager;
import org.springframework.web.accept.PathExtensionContentNegotiationStrategy;
import org.springframework.web.servlet.HandlerExceptionResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.mvc.method.annotation.ExceptionHandlerExceptionResolver;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Configuration
public class WebMvcExceptionConfig implements WebMvcConfigurer {

    /**
     * Configures a custom exception resolver that overrides content negotiation for errors
     */
    @Override
    public void extendHandlerExceptionResolvers(List<HandlerExceptionResolver> resolvers) {
        for (HandlerExceptionResolver resolver : resolvers) {
            if (resolver instanceof ExceptionHandlerExceptionResolver) {
                configureExceptionResolver((ExceptionHandlerExceptionResolver) resolver);
                break;
            }
        }
    }

    private void configureExceptionResolver(ExceptionHandlerExceptionResolver resolver) {
        // Create a map of file extensions to media types
        Map<String, MediaType> mediaTypes = new HashMap<>();
        mediaTypes.put("json", MediaType.APPLICATION_JSON);
        mediaTypes.put("xml", MediaType.APPLICATION_XML);
        mediaTypes.put("png", MediaType.IMAGE_PNG);

        // Create a content negotiation manager that respects Accept headers
        ContentNegotiationManager manager = new ContentNegotiationManager(
                new PathExtensionContentNegotiationStrategy(mediaTypes)
        );

        resolver.setContentNegotiationManager(manager);

        // Ensure the resolver is properly initialized with our custom config
        resolver.afterPropertiesSet();
    }
}