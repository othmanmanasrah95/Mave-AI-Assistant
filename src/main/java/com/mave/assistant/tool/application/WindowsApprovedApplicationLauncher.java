package com.mave.assistant.tool.application;

import com.mave.assistant.tool.ToolException;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
public class WindowsApprovedApplicationLauncher implements ApprovedApplicationLauncher {

	private static final Logger logger = LoggerFactory.getLogger(WindowsApprovedApplicationLauncher.class);

	private final ApprovedApplicationCatalog catalog;

	public WindowsApprovedApplicationLauncher(ApprovedApplicationCatalog catalog) {
		this.catalog = catalog;
	}

	@Override
	public ApplicationLaunchResult launch(String applicationId) {
		ApprovedApplication application = this.catalog.find(applicationId)
			.orElseThrow(() -> new ToolException(HttpStatus.BAD_REQUEST, "Invalid application",
					"Application is not approved."));
		try {
			new ProcessBuilder(application.command()).start();
			logger.info("Approved application launched applicationId={}", application.id());
			return new ApplicationLaunchResult(true, application.displayName() + " was opened.");
		}
		catch (IOException ex) {
			logger.warn("Approved application launch failed applicationId={}", application.id());
			return new ApplicationLaunchResult(false, application.displayName() + " could not be opened.");
		}
	}

}
