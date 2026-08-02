package com.mave.assistant;

import com.mave.assistant.config.AssistantProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(AssistantProperties.class)
public class MaveAssistantApplication {

	public static void main(String[] args) {
		SpringApplication.run(MaveAssistantApplication.class, args);
	}

}
