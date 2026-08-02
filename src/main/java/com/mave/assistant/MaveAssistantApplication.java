package com.mave.assistant;

import com.mave.assistant.config.AssistantProperties;
import com.mave.assistant.config.VoicePipelineProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@EnableConfigurationProperties({ AssistantProperties.class, VoicePipelineProperties.class })
public class MaveAssistantApplication {

	public static void main(String[] args) {
		SpringApplication.run(MaveAssistantApplication.class, args);
	}

}
