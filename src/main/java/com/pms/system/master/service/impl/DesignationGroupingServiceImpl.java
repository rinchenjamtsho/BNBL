package com.pms.system.master.service.impl;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.designation.DesignationTitleKey;
import com.pms.system.designation.service.DesignationService;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.enums.EmploymentStatus;
import com.pms.system.enums.PerformanceGroup;
import com.pms.system.master.repository.DesignationGroupingRepository;
import com.pms.system.master.repository.EmployeeGroupRepository;
import com.pms.system.master.service.DesignationGroupingService;
import com.pms.system.pms.dto.DesignationDTO;
import com.pms.system.pms.dto.DesignationGroupingDTO;
import com.pms.system.pms.entity.DesignationGrouping;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.entity.EmployeeGroup;
import com.pms.system.pms.mapper.DesignationGroupingMapper;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional
public class DesignationGroupingServiceImpl implements DesignationGroupingService {

	private final DesignationGroupingRepository groupingRepository;
	private final DesignationService designationService;
	private final EmployeeGroupRepository employeeGroupRepository;
	private final EmployeeRepository employeeRepository;
	private final DesignationGroupingMapper groupingMapper;

	@Override
	@Transactional(readOnly = true)
	public List<DesignationGroupingDTO> getAll() {
		return groupingRepository.findAllByOrderByDesignationCodeAsc().stream()
				.map(this::toDto).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<DesignationGroupingDTO> getAllGroupedByTitle() {
		List<DesignationDTO> designations = designationService.getAllDesignation();
		Map<String, String> titlesByCode = designationTitlesByCode(designations);
		Map<String, List<DesignationGrouping>> mappingsByTitle = new TreeMap<>();
		Map<String, String> titleLabels = new HashMap<>();
		for (DesignationGrouping mapping : groupingRepository.findAllByOrderByDesignationCodeAsc()) {
			String title = titlesByCode.getOrDefault(normalizeCode(mapping.getDesignationCode()),
					mapping.getDesignationCode());
			String titleKey = DesignationTitleKey.normalize(title);
			titleLabels.putIfAbsent(titleKey, title);
			mappingsByTitle.computeIfAbsent(titleKey, key -> new ArrayList<>()).add(mapping);
		}
		return mappingsByTitle.entrySet().stream()
				.map(entry -> toGroupedDto(entry.getValue(), titleLabels.get(entry.getKey())))
				.toList();
	}

	@Override
	@Transactional(readOnly = true)
	public DesignationGroupingDTO getById(Long id) {
		return groupingRepository.findById(id).map(this::toDto)
				.orElseThrow(() -> new IllegalArgumentException("Designation grouping was not found."));
	}

	@Override
	@Transactional(readOnly = true)
	public DesignationGroupingDTO getGroupedById(Long id) {
		DesignationGrouping selected = groupingRepository.findById(id)
				.orElseThrow(() -> new IllegalArgumentException("Designation grouping was not found."));
		List<DesignationDTO> designations = designationService.getAllDesignation();
		String title = titleForCode(selected.getDesignationCode(), designations);
		String titleKey = DesignationTitleKey.normalize(title);
		List<DesignationGrouping> sameTitleMappings = groupingRepository.findAllByOrderByDesignationCodeAsc().stream()
				.filter(mapping -> titleKey.equals(DesignationTitleKey.normalize(
						titleForCode(mapping.getDesignationCode(), designations))))
				.toList();
		return toGroupedDto(sameTitleMappings, title);
	}

	@Override
	public DesignationGroupingDTO save(DesignationGroupingDTO dto) {
		DesignationSelection selection = resolveDesignationSelection(
				dto.getDesignationCode(), designationService.getAllDesignation());
		List<String> designationCodes = selection.designations().stream()
				.map(DesignationDTO::getDesignationCode)
				.filter(code -> code != null && !code.isBlank())
				.distinct()
				.toList();
		Set<String> designationCodeKeys = designationCodes.stream()
				.map(this::normalizeCode)
				.collect(Collectors.toSet());

		EmployeeGroup employeeGroup = employeeGroupRepository.findById(dto.getEmployeeGroupId())
				.orElseThrow(() -> new IllegalArgumentException("Select a valid performance group."));
		PerformanceGroup category = PerformanceGroup.from(employeeGroup)
				.orElseThrow(() -> new IllegalArgumentException("Only Group A, B, C, or D can be assigned."));
		if (!Boolean.TRUE.equals(employeeGroup.getActive())) {
			throw new IllegalArgumentException(category.getName() + " is inactive.");
		}

		if (dto.getId() != null) {
			DesignationGrouping selectedMapping = groupingRepository.findById(dto.getId())
					.orElseThrow(() -> new IllegalArgumentException("Designation grouping was not found."));
			if (!designationCodeKeys.contains(normalizeCode(selectedMapping.getDesignationCode()))) {
				throw new IllegalArgumentException("An existing mapping cannot be moved to another designation.");
			}
		}

		boolean active = dto.getActive() == null || dto.getActive();
		if (!active && designationCodes.stream()
				.flatMap(code -> employeeRepository.findByDesignationCodeIgnoreCase(code).stream())
				.anyMatch(employee -> employee.getEmploymentStatus() == null
						|| employee.getEmploymentStatus() == EmploymentStatus.ACTIVE)) {
			throw new IllegalArgumentException("This designation has active employees. Reassign them before deactivating its group mapping.");
		}

		List<DesignationGrouping> existingMappings = groupingRepository
				.findAllByDesignationCodeIn(designationCodes);
		if (dto.getId() == null && !existingMappings.isEmpty()) {
			throw new IllegalArgumentException(
					"A performance group is already configured for this designation. Edit the existing mapping instead.");
		}
		Map<String, DesignationGrouping> existingByCode = new HashMap<>();
		existingMappings.forEach(mapping -> existingByCode.putIfAbsent(
				normalizeCode(mapping.getDesignationCode()), mapping));

		List<DesignationGrouping> savedMappings = new ArrayList<>();
		for (DesignationDTO designation : selection.designations()) {
			if (designation.getDesignationCode() == null || designation.getDesignationCode().isBlank()) {
				continue;
			}
			String codeKey = normalizeCode(designation.getDesignationCode());
			DesignationGrouping mapping = existingByCode.get(codeKey);
			if (mapping == null) {
				mapping = new DesignationGrouping();
				mapping.setDesignationCode(designation.getDesignationCode());
			}
			mapping.setEmployeeGroup(employeeGroup);
			mapping.setActive(active);
			savedMappings.add(groupingRepository.save(mapping));
		}
		return toGroupedDto(savedMappings, selection.title());
	}

	private DesignationSelection resolveDesignationSelection(String selection, List<DesignationDTO> designations) {
		if (selection == null || selection.isBlank()) {
			throw new IllegalArgumentException("Select a designation.");
		}
		String title = null;
		List<DesignationDTO> matches;
		if (DesignationTitleKey.isSelector(selection)) {
			String titleKey = DesignationTitleKey.keyFromSelector(selection);
			matches = designations.stream()
					.filter(designation -> titleKey.equals(DesignationTitleKey.normalize(
							DesignationTitleKey.label(designation))))
					.toList();
			if (!matches.isEmpty()) {
				title = DesignationTitleKey.label(matches.get(0));
			}
		} else {
			matches = designations.stream()
					.filter(designation -> designation.getDesignationCode() != null
							&& designation.getDesignationCode().equalsIgnoreCase(selection))
					.findFirst()
					.map(List::of)
					.orElseGet(List::of);
			if (!matches.isEmpty()) {
				title = DesignationTitleKey.label(matches.get(0));
			}
		}
		if (matches.isEmpty()) {
			throw new IllegalArgumentException("Designation was not found.");
		}

		Map<String, DesignationDTO> uniqueCodes = new LinkedHashMap<>();
		for (DesignationDTO designation : matches) {
			if (designation.getDesignationCode() != null && !designation.getDesignationCode().isBlank()) {
				uniqueCodes.putIfAbsent(normalizeCode(designation.getDesignationCode()), designation);
			}
		}
		if (uniqueCodes.isEmpty()) {
			throw new IllegalArgumentException("The selected designation has no employee codes.");
		}
		return new DesignationSelection(title, new ArrayList<>(uniqueCodes.values()));
	}

	private Map<String, String> designationTitlesByCode(List<DesignationDTO> designations) {
		Map<String, String> titlesByCode = new HashMap<>();
		for (DesignationDTO designation : designations) {
			String code = normalizeCode(designation.getDesignationCode());
			String title = DesignationTitleKey.label(designation);
			if (!code.isEmpty() && !title.isEmpty()) {
				titlesByCode.putIfAbsent(code, title);
			}
		}
		return titlesByCode;
	}

	private String titleForCode(String designationCode, List<DesignationDTO> designations) {
		String codeKey = normalizeCode(designationCode);
		return designations.stream()
				.filter(designation -> codeKey.equals(normalizeCode(designation.getDesignationCode())))
				.map(DesignationTitleKey::label)
				.filter(title -> !title.isBlank())
				.findFirst()
				.orElse(designationCode);
	}

	private DesignationGroupingDTO toGroupedDto(List<DesignationGrouping> mappings, String title) {
		DesignationGrouping first = mappings.get(0);
		DesignationGroupingDTO dto = new DesignationGroupingDTO();
		dto.setId(first.getId());
		dto.setDesignationCode(DesignationTitleKey.selector(title));
		dto.setDesignationName(title);

		Set<Long> groupIds = new HashSet<>();
		Set<String> groupNames = new TreeSet<>();
		boolean hasUnassignedGroup = false;
		Set<Boolean> activeValues = new HashSet<>();
		for (DesignationGrouping mapping : mappings) {
			EmployeeGroup group = mapping.getEmployeeGroup();
			if (group == null) {
				hasUnassignedGroup = true;
			} else {
				groupIds.add(group.getId());
				if (group.getGroupName() != null && !group.getGroupName().isBlank()) {
					groupNames.add(group.getGroupName());
				}
			}
			activeValues.add(mapping.getActive());
		}

		if (groupIds.size() == 1 && !hasUnassignedGroup) {
			EmployeeGroup group = mappings.stream()
					.map(DesignationGrouping::getEmployeeGroup)
					.filter(Objects::nonNull)
					.findFirst()
					.orElseThrow();
			dto.setEmployeeGroupId(group.getId());
			dto.setGroupCode(group.getGroupCode());
			dto.setGroupName(group.getGroupName());
		} else if (!groupNames.isEmpty() || hasUnassignedGroup) {
			List<String> labels = new ArrayList<>(groupNames);
			if (hasUnassignedGroup) {
				labels.add("Unassigned");
			}
			dto.setGroupName(labels.size() == 1 ? labels.get(0) : "Mixed: " + String.join(", ", labels));
		}
		dto.setActive(activeValues.size() == 1 ? activeValues.iterator().next() : null);
		return dto;
	}

	private DesignationGroupingDTO toDto(DesignationGrouping grouping) {
		DesignationGroupingDTO dto = groupingMapper.toDto(grouping);
		dto.setDesignationName(designationService.getAllDesignation().stream()
				.filter(designation -> designation.getDesignationCode().equalsIgnoreCase(grouping.getDesignationCode()))
				.map(DesignationDTO::getDesignationName)
				.findFirst()
				.orElse(grouping.getDesignationCode()));
		return dto;
	}

	private String normalizeCode(String value) {
		return value == null ? "" : value.trim().toUpperCase(java.util.Locale.ROOT);
	}

	private record DesignationSelection(String title, List<DesignationDTO> designations) {
	}
}
