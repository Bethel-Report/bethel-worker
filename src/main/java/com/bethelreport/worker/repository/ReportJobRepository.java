package com.bethelreport.worker.repository;

import com.bethelreport.worker.model.ReportJob;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReportJobRepository extends JpaRepository<ReportJob, UUID> {}
