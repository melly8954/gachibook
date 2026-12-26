/** 대체 이미지의 색을 고르는 카테고리의 순서(0부터). 목록에 없으면 0이다 (007 research R10) */
export const categoryOrder = (categories: readonly { id: number }[] | undefined, categoryId: number): number =>
  Math.max(categories?.findIndex(({ id }) => id === categoryId) ?? 0, 0);
