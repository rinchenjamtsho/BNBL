package com.pms.system.goal.service.impl;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Set;
import java.util.UUID;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import com.pms.system.goal.service.TaskService;
import com.pms.system.pms.dto.TaskDTO;
import com.pms.system.pms.entity.Task;
import com.pms.system.pms.mapper.TaskMapper;
import com.pms.system.pms.repository.TaskRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class TaskServiceImpl implements TaskService {

	private final TaskRepository taskRepository;
	private final TaskMapper taskMapper;

	@Value("${file.upload-dir:./uploads}")
	private String uploadDirectory;

	@Override
	public TaskDTO createTask(TaskDTO dto, MultipartFile supportingDocument) {
		log.info("Creating task: {}", dto.getTaskTitle());
		validateTask(dto);
		Task task = taskMapper.toEntity(dto);
		storeDocument(task, supportingDocument);
		Task savedTask = taskRepository.save(task);
		return taskMapper.toDTO(savedTask);
	}

	@Override
	public TaskDTO getTaskById(Long id) {
		log.info("Getting task by id: {}", id);
		Task task = taskRepository.findById(id)
				.orElseThrow(() -> new IllegalArgumentException("Task not found with id: " + id));
		return taskMapper.toDTO(task);
	}

	@Override
	public List<TaskDTO> getTasksByGoalId(Long goalId) {
		log.info("Getting tasks for goal id: {}", goalId);
		List<Task> tasks = taskRepository.findByGoalIdOrderByTaskTitleAsc(goalId);
		return tasks.stream()
				.map(taskMapper::toDTO)
				.collect(Collectors.toList());
	}

	@Override
	public TaskDTO updateTask(Long id, TaskDTO dto, MultipartFile supportingDocument) {
		log.info("Updating task: {}", id);
		Task existingTask = taskRepository.findById(id)
				.orElseThrow(() -> new IllegalArgumentException("Task not found with id: " + id));
		if (!existingTask.getGoalId().equals(dto.getGoalId())) {
			throw new IllegalArgumentException("The selected task does not belong to this goal.");
		}
		validateTask(dto);
		existingTask.setTaskTitle(dto.getTaskTitle().trim());
		existingTask.setTaskDetail(dto.getTaskDetail());
		existingTask.setCompletionPercentage(dto.getCompletionPercentage());
		storeDocument(existingTask, supportingDocument);

		Task updatedTask = taskRepository.save(existingTask);
		return taskMapper.toDTO(updatedTask);
	}

	@Override
	@Transactional(readOnly = true)
	public Resource getSupportingDocument(String path) {
		Path documentPath = resolveDocumentPath(path);
		if (!Files.isRegularFile(documentPath)) {
			throw new IllegalArgumentException("Supporting document was not found.");
		}
		try {
			Resource resource = new UrlResource(documentPath.toUri());
			if (!resource.exists() || !resource.isReadable()) {
				throw new IllegalArgumentException("Supporting document cannot be read.");
			}
			return resource;
		} catch (IOException e) {
			throw new IllegalStateException("Unable to read supporting document.", e);
		}
	}

	private void storeDocument(Task task, MultipartFile file) {
		if (file == null || file.isEmpty()) {
			return;
		}
		String originalName = StringUtils.cleanPath(file.getOriginalFilename() == null
				? "document" : file.getOriginalFilename());
		if (originalName.contains("..") || originalName.isBlank()) {
			throw new IllegalArgumentException("Choose a valid supporting document.");
		}
		String extension = StringUtils.getFilenameExtension(originalName);
		Set<String> allowedExtensions = Set.of("pdf", "doc", "docx", "xls", "xlsx",
				"ppt", "pptx", "txt", "csv", "png", "jpg", "jpeg");
		if (extension == null || !allowedExtensions.contains(extension.toLowerCase())) {
			throw new IllegalArgumentException("Upload a PDF, Office document, text, CSV, or image file.");
		}

		String storedName = UUID.randomUUID() + "." + extension.toLowerCase();
		Path target = resolveDocumentPath(storedName);
		try {
			Files.createDirectories(target.getParent());
			file.transferTo(target);
		} catch (IOException e) {
			throw new IllegalStateException("Unable to store supporting document.", e);
		}
		task.setSupportingDocument(originalName);
		task.setSupportingDocumentPath(storedName);
	}

	private Path resolveDocumentPath(String storedName) {
		Path directory = Paths.get(uploadDirectory, "goal-tasks").toAbsolutePath().normalize();
		Path document = directory.resolve(storedName).normalize();
		if (!document.startsWith(directory)) {
			throw new IllegalArgumentException("Invalid supporting document path.");
		}
		return document;
	}

	private void validateTask(TaskDTO dto) {
		if (dto.getTaskTitle() == null || dto.getTaskTitle().isBlank()) {
			throw new IllegalArgumentException("Enter a task title.");
		}
		if (dto.getCompletionPercentage() == null
				|| dto.getCompletionPercentage() < 0 || dto.getCompletionPercentage() > 100) {
			throw new IllegalArgumentException("Task completion must be between 0 and 100.");
		}
	}

	@Override
	public void deleteTask(Long id) {
		log.info("Deleting task: {}", id);
		Task task = taskRepository.findById(id)
				.orElseThrow(() -> new IllegalArgumentException("Task not found with id: " + id));
		task.setActive(false);
		taskRepository.save(task);
	}

	@Override
	public Double calculateTotalCompletion(Long goalId) {
		log.info("Calculating total completion for goal id: {}", goalId);
		List<Task> tasks = taskRepository.findByGoalIdOrderByTaskTitleAsc(goalId);
		
		if (tasks.isEmpty()) {
			return 0.0;
		}
		
		double totalCompletion = tasks.stream()
				.mapToDouble(task -> task.getCompletionPercentage() != null ? task.getCompletionPercentage() : 0.0)
				.sum();
		
		// Cap at 100%
		return Math.min(totalCompletion, 100.0);
	}
}
