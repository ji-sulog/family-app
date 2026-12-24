package com.family.app;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;

/** 로그인은 AuthService가 하므로 스프링이 만드는 기본 사용자는 쓰지 않는다. */
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class FamilyAppApplication {

	public static void main(String[] args) {
		SpringApplication.run(FamilyAppApplication.class, args);
	}

}
