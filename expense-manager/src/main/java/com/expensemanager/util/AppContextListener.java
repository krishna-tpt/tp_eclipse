package com.expensemanager.util;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.expensemanager.service.SchedulerEngine;

import jakarta.servlet.ServletContext;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;

@WebListener
public class AppContextListener implements ServletContextListener {

	private static final Logger log = LoggerFactory.getLogger(AppContextListener.class);
	private static ServletContext context;

	@Override
	public void contextInitialized(ServletContextEvent sce) {

		context = sce.getServletContext();
		String url  = getConfig(sce, "DB_URL");
		String user = getConfig(sce, "DB_USER");
		String pass = getConfig(sce, "DB_PASSWORD");

		log.info("DB_URL = {}", url);          
		log.info("DB Start to Connect...");

		// Background thread: Tomcat block aagaadhu, port 9000 open aagum
		new Thread(() -> {
			try {
				Class.forName("org.postgresql.Driver");
				DBConnection.init(url, user, pass);
				log.info("Expense Manager started — DB connected");

				SchedulerEngine.getInstance().start();
				log.info("SchedulerEngine started");
			} catch (Throwable e) {
				log.error("Startup init failed: {}", e.getMessage(), e);
			}
		}, "db-init").start();
	}

	public static ServletContext getContext() {
		return context;
	}

	@Override
	public void contextDestroyed(ServletContextEvent sce) {
		log.info("DB Shutdown....");
		DBConnection.shutdown();
	}
	
	private String getConfig(ServletContextEvent sce, String key) {
		String v = System.getenv(key);
		if (v == null || v.isEmpty()) {
			v = sce.getServletContext().getInitParameter(key);
		}
		return v;
	}
}
