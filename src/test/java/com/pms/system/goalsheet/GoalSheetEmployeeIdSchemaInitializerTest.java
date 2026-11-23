package com.pms.system.goalsheet;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.ApplicationArguments;
import org.springframework.jdbc.core.JdbcTemplate;

@ExtendWith(MockitoExtension.class)
class GoalSheetEmployeeIdSchemaInitializerTest {

	@Mock
	private JdbcTemplate jdbcTemplate;

	@InjectMocks
	private GoalSheetEmployeeIdSchemaInitializer initializer;

	@Test
	void makesLegacyEmployeeIdColumnNullable() {
		when(jdbcTemplate.queryForList(anyString(), eq(String.class))).thenReturn(List.of("NO"));

		initializer.run(mock(ApplicationArguments.class));

		verify(jdbcTemplate).execute("ALTER TABLE tbl_goal_sheet MODIFY COLUMN employee_id BIGINT NULL");
	}

	@Test
	void leavesAlreadyNullableEmployeeIdColumnUnchanged() {
		when(jdbcTemplate.queryForList(anyString(), eq(String.class))).thenReturn(List.of("YES"));

		initializer.run(mock(ApplicationArguments.class));

		verify(jdbcTemplate, never()).execute(anyString());
	}

	@Test
	void reportsWhenGoalSheetColumnIsMissing() {
		when(jdbcTemplate.queryForList(anyString(), eq(String.class))).thenReturn(List.of());

		assertThrows(IllegalStateException.class, () -> initializer.run(mock(ApplicationArguments.class)));

		verify(jdbcTemplate, never()).execute(anyString());
	}
}
