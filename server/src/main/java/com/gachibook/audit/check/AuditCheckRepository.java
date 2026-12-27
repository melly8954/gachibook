package com.gachibook.audit.check;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

interface AuditCheckRepository extends JpaRepository<AuditCheck, Long> {

    /** @param months 달마다 1일 */
    List<AuditCheck> findByMonthIn(Collection<LocalDate> months);
}
