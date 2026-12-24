package com.gachibook.support.probe;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProbeItemRepository extends JpaRepository<ProbeItem, Long> {

    List<ProbeItem> findTop11ByIdLessThanOrderByIdDesc(long id);
}
