package com.mave.assistant.tool.application;

import java.util.List;
import java.util.Optional;

public interface ApprovedApplicationCatalog {

	List<ApprovedApplication> listApproved();

	Optional<ApprovedApplication> find(String applicationId);

}
