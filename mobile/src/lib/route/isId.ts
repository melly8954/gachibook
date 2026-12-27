/** 경로의 번호가 서버가 읽을 수 있는 값인지 */
export const isId = (value: unknown): value is string => typeof value === 'string' && /^[1-9]\d{0,17}$/.test(value);
