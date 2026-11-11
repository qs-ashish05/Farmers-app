package com.example.farmersApp;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;

@SpringBootApplication(exclude = {DataSourceAutoConfiguration.class})
public class FarmersAppApplication {

	public static void main(String[] args) {
		SpringApplication.run(FarmersAppApplication.class, args);
	}

}
