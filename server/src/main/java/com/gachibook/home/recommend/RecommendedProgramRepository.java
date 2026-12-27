package com.gachibook.home.recommend;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface RecommendedProgramRepository extends JpaRepository<RecommendedProgram, Long> {

    List<RecommendedProgram> findAllByOrderByDisplayOrderAscIdAsc();

    boolean existsByProgramId(long programId);

    @Query("select coalesce(max(r.displayOrder), 0) from RecommendedProgram r")
    int findLastDisplayOrder();
}
