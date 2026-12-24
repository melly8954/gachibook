package com.gachibook.pricerange;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PriceRangeRepository extends JpaRepository<PriceRange, Long> {

    List<PriceRange> findAllByOrderByDisplayOrderAscIdAsc();
}
