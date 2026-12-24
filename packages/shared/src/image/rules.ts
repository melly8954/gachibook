/** 올릴 수 있는 사진의 조건. 올리기 전에 미리 알리는 용도이고 최종 판단은 서버가 한다 (001 FR-021) */
export const IMAGE_RULES = {
  types: ['image/jpeg', 'image/png', 'image/webp'],
  maxBytes: 10 * 1024 * 1024,
  /** 가로와 세로 각각의 최대 픽셀 */
  maxSide: 8000,
} as const;
