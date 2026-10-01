package com.pms.system.pms.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.pms.system.pms.entity.SystemConfig;

@Repository
public interface SystemConfigRepository extends JpaRepository<SystemConfig, Long> {

	Optional<SystemConfig> findByConfigKey(String configKey);

	boolean existsByConfigKey(String configKey);

	List<SystemConfig> findByActiveTrueOrderByConfigKeyAsc();

	List<SystemConfig> findByConfigTypeOrderByConfigKeyAsc(String configType);
}
