package com.curtain.ticket.config;

import java.nio.file.Path;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class MediaResourceConfig implements WebMvcConfigurer {

    private final Path movieMediaRoot;

    public MediaResourceConfig(@Value("${app.media.root:../media}") String mediaRoot) {
        this.movieMediaRoot = Path.of(mediaRoot).toAbsolutePath().normalize().resolve("movies");
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/media/movies/**")
                .addResourceLocations(movieMediaRoot.toUri().toString());
    }
}
