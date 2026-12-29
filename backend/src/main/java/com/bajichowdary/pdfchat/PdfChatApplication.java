package com.bajichowdary.pdfchat;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class PdfChatApplication {

    public static void main(String[] args) {
        SpringApplication.run(PdfChatApplication.class, args);
    }
}
