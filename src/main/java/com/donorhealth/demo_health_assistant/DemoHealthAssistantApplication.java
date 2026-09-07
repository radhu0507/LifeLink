package com.donorhealth.demo_health_assistant;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

import java.time.Clock;

@SpringBootApplication
public class DemoHealthAssistantApplication {

	public static void main(String[] args) {
		SpringApplication.run(DemoHealthAssistantApplication.class, args);
	}

	@Bean
	public Clock clock() {
		return Clock.systemDefaultZone();
	}

}
