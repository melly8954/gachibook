/** 주소의 번호가 서버가 읽을 수 있는 값인지 */
export const isId = (value: string | null | undefined): value is string => /^[1-9]\d{0,17}$/.test(value ?? '');
