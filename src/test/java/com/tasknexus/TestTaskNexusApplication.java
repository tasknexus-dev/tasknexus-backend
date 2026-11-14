package com.tasknexus;

import org.springframework.boot.SpringApplication;

public class TestTaskNexusApplication {

	public static void main(String[] args) {
		SpringApplication.from(TaskNexusApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
