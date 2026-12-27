/** 배너와 추천의 노출 상태 색 (ui-design 2장 "배너와 추천의 노출 상태 색") */
export const homeStatusTone = (status: string) =>
  status === 'LIVE' ? 'green' : status === 'UPCOMING' ? 'yellow' : 'gray';
