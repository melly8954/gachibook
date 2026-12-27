package com.gachibook.common.export;

import com.gachibook.category.CategoryIcon;
import com.gachibook.common.security.Role;
import com.gachibook.home.banner.BannerLinkType;
import com.gachibook.notice.NoticeAudience;
import com.gachibook.terms.TermsType;

/** 운영 기록에 적는, 고르는 값의 이름 (012 research R6). 화면의 이름과 같은지 테스트가 비교한다 */
public final class ValueName {

    private ValueName() {
    }

    public static String ofRole(Role role) {
        return switch (role) {
            case SUPER_ADMIN -> "최고 관리자";
            case OPERATIONS -> "운영 담당";
            case CONTENT -> "콘텐츠 담당";
            case CUSTOMER, HOST -> throw new IllegalArgumentException("운영자의 역할이 아님: " + role);
        };
    }

    public static String ofTerms(TermsType type) {
        return switch (type) {
            case TERMS_OF_SERVICE -> "이용약관";
            case PRIVACY_CONSENT -> "개인정보 수집·이용 동의문";
            case PRIVACY_POLICY -> "개인정보처리방침";
        };
    }

    public static String ofAudience(NoticeAudience audience) {
        return switch (audience) {
            case ALL -> "전체";
            case HOST -> "호스트 대상";
        };
    }

    public static String ofBannerLink(BannerLinkType type) {
        return switch (type) {
            case NONE -> "없음";
            case PROGRAM -> "프로그램";
            case CATEGORY -> "카테고리";
            case NOTICE -> "공지";
        };
    }

    public static String ofIcon(CategoryIcon icon) {
        return switch (icon) {
            case AMPHORA -> "항아리";
            case CHEF_HAT -> "요리사 모자";
            case COOKING_POT -> "냄비";
            case CROISSANT -> "크루아상";
            case CAKE_SLICE -> "조각 케이크";
            case PALETTE -> "팔레트";
            case BRUSH -> "붓";
            case LEAF -> "잎";
            case PENCIL -> "연필";
            case SCISSORS -> "가위";
            case HAMMER -> "망치";
            case GEM -> "보석";
            case SHIRT -> "옷";
            case FLOWER -> "꽃";
            case SPROUT -> "새싹";
            case FLAME -> "불꽃";
            case MUSIC -> "음표";
            case DUMBBELL -> "아령";
            case BOOK_OPEN -> "책";
            case COFFEE -> "커피";
            case WINE -> "와인잔";
            case CAMERA -> "카메라";
            case SPARKLES -> "반짝임";
            case SHAPES -> "도형";
        };
    }
}
