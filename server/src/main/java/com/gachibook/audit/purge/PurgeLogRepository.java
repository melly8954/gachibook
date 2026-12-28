package com.gachibook.audit.purge;

import org.springframework.data.jpa.repository.JpaRepository;

interface PurgeLogRepository extends JpaRepository<PurgeLog, Long> {
}
