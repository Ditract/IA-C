package com.sanez.app;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.modulith.Modulith;

@SpringBootApplication
@Modulith
public class AclApplication {

	public static void main(String[] args) {
		SpringApplication.run(AclApplication.class, args);
	}

}
