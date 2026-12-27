package com.gachibook.audit.access;

import org.springframework.data.jpa.repository.JpaRepository;

interface AccessLogRepository extends JpaRepository<AccessLog, Long> {
}
