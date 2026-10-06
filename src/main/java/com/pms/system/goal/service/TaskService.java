package com.pms.system.goal.service;

import java.util.List;

import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

import com.pms.system.pms.dto.TaskDTO;

public interface TaskService {

	TaskDTO createTask(TaskDTO dto, MultipartFile supportingDocument);

	TaskDTO getTaskById(Long id);

	List<TaskDTO> getTasksByGoalId(Long goalId);

	TaskDTO updateTask(Long id, TaskDTO dto, MultipartFile supportingDocument);

	Resource getSupportingDocument(String path);

	void deleteTask(Long id);

	Double calculateTotalCompletion(Long goalId);
}
