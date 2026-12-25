package com.pms.system.pms.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.pms.system.enums.KpiStatus;
import com.pms.system.enums.GoalReviewStatus;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GoalDTO {

	private Long id;

	private String goalCode;

	private String goalTitle;

	private String description;

	private Long goalSheetId;

	private String goalSheetTitle;

	private Integer versionNumber;

	private String revisionHistory;

	private Long strategicObjectiveId;

	private String strategicObjectiveName;

	private Long okrId;

	private String okrName;

	private Long bscPerspectiveId;

	private String bscPerspectiveName;

	private Double weightage;

	private String weightageBreakdown;

	private String target;

	private String unit;

	private String subMilestones;

	private String baseline;

	private String calculationMethod;

	private String evidenceSource;

	private String blockers;

	private String actualValue;

	private BigDecimal actualValueMinimum;

	private BigDecimal actualValueMaximum;

	private BigDecimal achievementPercentage;

	private BigDecimal manualScore;

	private String rationale;

	private String measures;

	private String ratingGuideline;

	private String rating1Description;

	private String rating2Description;

	private String rating3Description;

	private String rating4Description;

	private String rating5Description;

	private Long ratingScaleId;

	private Long selfRatingScaleId;

	private String selfFeedback;

	private String ratingDone;

	private String selfRatingDone;

	private Double weightedScore;

	private Long assignedEmployeeId;

	private String assignedEmployeeName;

	private String remarks;

	private String startDate;

	private String deadline;

	private KpiStatus status;

	private GoalReviewStatus employeeReviewStatus;

	private String employeeReviewComments;

	private Double progressPercentage;

	private LocalDateTime employeeCompletionSavedAt;

	private String employeeComments;

	private String completionEvidence;

	private String supervisorComments;
}
