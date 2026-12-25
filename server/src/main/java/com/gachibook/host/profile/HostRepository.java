package com.gachibook.host.profile;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface HostRepository extends JpaRepository<Host, Long> {

    Optional<Host> findByMemberId(long memberId);

    @Modifying
    @Query("delete from Host h where h.memberId = :memberId")
    void deleteByMemberId(long memberId);
}
