package com.example.syndicate;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class SyndicateApplication {

	public static void main(String[] args) {
		SpringApplication.run(SyndicateApplication.class, args);
	}

}
