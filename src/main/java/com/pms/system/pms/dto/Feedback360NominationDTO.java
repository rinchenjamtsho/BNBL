package com.pms.system.pms.dto;

import java.util.ArrayList;
import java.util.List;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class Feedback360NominationDTO {

	private List<Long> peerIds = new ArrayList<>();
	private List<Long> subordinateIds = new ArrayList<>();
	private List<Long> supervisorIds = new ArrayList<>();
}
