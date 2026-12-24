package com.logitrack.servico_autenticacao;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;

@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class ServicoAutenticacaoApplication {

	public static void main(String[] args) {
		SpringApplication.run(ServicoAutenticacaoApplication.class, args);
	}

}
