package com.pms.system.goalsheet;

import java.util.List;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class GoalSheetEmployeeIdSchemaInitializer implements ApplicationRunner {

	private static final String COLUMN_NULLABILITY_QUERY = """
			SELECT IS_NULLABLE
			FROM information_schema.COLUMNS
			WHERE TABLE_SCHEMA = DATABASE()
			  AND TABLE_NAME = 'tbl_goal_sheet'
			  AND COLUMN_NAME = 'employee_id'
			""";

	private final JdbcTemplate jdbcTemplate;

	@Override
	public void run(ApplicationArguments args) {
		List<String> nullability = jdbcTemplate.queryForList(COLUMN_NULLABILITY_QUERY, String.class);
		if (nullability.isEmpty()) {
			throw new IllegalStateException(
					"Cannot verify tbl_goal_sheet.employee_id nullability; ensure the goal sheet table exists.");
		}

		if (!"YES".equalsIgnoreCase(nullability.get(0))) {
			jdbcTemplate.execute("ALTER TABLE tbl_goal_sheet MODIFY COLUMN employee_id BIGINT NULL");
			log.info("Updated tbl_goal_sheet.employee_id to allow null values for corporate scorecards.");
		}
	}
}
