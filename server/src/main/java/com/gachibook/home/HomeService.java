package com.gachibook.home;

import com.gachibook.home.banner.BannerQuery;
import com.gachibook.home.recommend.RecommendationQuery;
import com.gachibook.program.search.ProgramCardService;
import com.gachibook.program.search.ProgramSearchService;
import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 손님 홈 조회 (010 FR-004, C-01, research R8) */
@Service
@Transactional(readOnly = true)
public class HomeService {

    private static final int UPCOMING_COUNT = 5;

    private final BannerQuery banners;
    private final RecommendationQuery recommendations;
    private final ProgramCardService cards;
    private final ProgramSearchService programs;
    private final Clock clock;

    public HomeService(BannerQuery banners, RecommendationQuery recommendations, ProgramCardService cards,
            ProgramSearchService programs, Clock clock) {
        this.banners = banners;
        this.recommendations = recommendations;
        this.cards = cards;
        this.programs = programs;
        this.clock = clock;
    }

    /** 지금 보일 배너, 추천, 곧 열리는 프로그램. 운영자의 변경이 바로 보이게 저장해 두지 않는다 (010 SC-001) */
    public Home get() {
        // 영역마다 다른 시각으로 보면 마감과 노출이 서로 어긋남
        Instant now = clock.instant();
        return new Home(banners.findLive(now), cards.getCards(recommendations.findLiveProgramIds(now), now),
                programs.findNearestBookable(UPCOMING_COUNT, now));
    }
}
