package com.gachibook.audit.access;

/** 검색하거나 내려받을 때의 조건 하나. 검색어는 가린 값이다 (012 research R8) */
public record AccessCondition(String label, String value) {
}
