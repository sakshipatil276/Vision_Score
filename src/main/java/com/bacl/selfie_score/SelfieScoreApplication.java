package com.bacl.selfie_score;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class SelfieScoreApplication {

	public static void main(String[] args) {
		SpringApplication.run(SelfieScoreApplication.class, args);
	}

}
