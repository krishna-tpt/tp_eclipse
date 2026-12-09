package com.erp.config;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class AdminBootstrap implements ApplicationRunner {
	private final JdbcTemplate db;
	private final PasswordEncoder encoder;
	private final Environment env;

	public AdminBootstrap(JdbcTemplate db, PasswordEncoder encoder, Environment env) {
		this.db = db;
		this.encoder = encoder;
		this.env = env;
	}

	@Override
	public void run(ApplicationArguments args) {
		String username = env.getProperty("ERP_ADMIN_USER"), password = env.getProperty("ERP_ADMIN_PASSWORD");
		if (username == null || username.isBlank() || password == null || password.length() < 12)
			return;
		Integer n = db.queryForObject("select count(*) from app_user", Integer.class);
		if (n == 0)
			db.update("insert into app_user(username,password_hash,display_name,role) values(?,?,?,'SUPER_ADMIN')",
					username, encoder.encode(password), env.getProperty("ERP_ADMIN_NAME", "ERP Administrator"));
	}
}
