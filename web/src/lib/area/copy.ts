import type { Area } from './area';

const polite = {
  notFoundTitle: '페이지를 찾을 수 없어요',
  notFoundBody: '주소가 바뀌었거나 없는 페이지예요.',
  forbiddenTitle: '볼 수 없는 화면이에요',
  forbiddenBody: '이 화면을 볼 권한이 없어요.',
  temporaryTitle: '잠시 문제가 생겼어요',
  temporaryBody: '잠시 뒤 다시 시도해 주세요.',
  temporaryAction: '요청을 처리하지 못했어요. 잠시 뒤 다시 시도해 주세요.',
  staleData: '최신 내용을 불러오지 못했어요.',
  leaveTitle: '이 화면에서 나갈까요?',
  leaveBody: '저장하지 않은 내용이 사라져요.',
  modifiedTitle: '다른 사용자가 먼저 수정했어요.',
  modifiedBody: '입력한 내용은 저장되지 않았어요. 최신 내용을 불러오면 입력한 내용이 사라져요.',
  processedTitle: '이미 처리됐어요.',
  imageType: 'JPG, PNG, WEBP 사진만 올릴 수 있어요.',
  imageBytes: '사진은 한 장에 10MB까지 올릴 수 있어요.',
  imageSide: '사진의 가로와 세로는 각각 8,000픽셀까지 올릴 수 있어요.',
  imageCount: (max: number) => `사진은 ${max}장까지 올릴 수 있어요.`,
  imageFailed: '사진을 올리지 못했어요. 다시 골라 주세요.',
  imageRejected: '올리지 못한 사진이 있어요.',
};

const formal: typeof polite = {
  notFoundTitle: '페이지를 찾을 수 없습니다',
  notFoundBody: '주소가 바뀌었거나 없는 페이지입니다.',
  forbiddenTitle: '권한이 없는 메뉴입니다',
  forbiddenBody: '이 화면을 볼 권한이 없습니다. 필요하면 최고 관리자에게 역할 변경을 요청하십시오.',
  temporaryTitle: '잠시 문제가 생겼습니다',
  temporaryBody: '잠시 뒤 다시 시도하십시오.',
  temporaryAction: '요청을 처리하지 못했습니다. 잠시 뒤 다시 시도하십시오.',
  staleData: '최신 내용을 불러오지 못했습니다.',
  leaveTitle: '이 화면에서 나가시겠습니까?',
  leaveBody: '저장하지 않은 내용이 사라집니다.',
  modifiedTitle: '다른 사용자가 먼저 수정했습니다.',
  modifiedBody: '입력한 내용은 저장되지 않았습니다. 최신 내용을 불러오면 입력한 내용이 사라집니다.',
  processedTitle: '이미 처리되었습니다.',
  imageType: 'JPG, PNG, WEBP 사진만 올릴 수 있습니다.',
  imageBytes: '사진은 한 장에 10MB까지 올릴 수 있습니다.',
  imageSide: '사진의 가로와 세로는 각각 8,000픽셀까지 올릴 수 있습니다.',
  imageCount: (max) => `사진은 ${max}장까지 올릴 수 있습니다.`,
  imageFailed: '사진을 올리지 못했습니다. 다시 고르십시오.',
  imageRejected: '올리지 못한 사진이 있습니다.',
};

/** 공통 부품의 문구. 관리자 콘솔은 합니다체, 나머지는 해요체 (ui-design 9장) */
export const copyOf = (area: Area) => (area === 'admin' ? formal : polite);
