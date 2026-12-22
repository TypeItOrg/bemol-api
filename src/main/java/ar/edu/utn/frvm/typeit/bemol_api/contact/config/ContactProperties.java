package ar.edu.utn.frvm.typeit.bemol_api.contact.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.contact")
public record ContactProperties(String recipient) {}
