package com.inventory.repository;

import com.inventory.model.EmailScheduledTask;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface EmailScheduledTaskRepository extends JpaRepository<EmailScheduledTask, Long> {
    List<EmailScheduledTask> findAllByOrderByIdDesc();
    List<EmailScheduledTask> findByEnabledTrue();
}