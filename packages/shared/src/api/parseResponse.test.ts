import { describe, expect, it } from 'vitest';

import { errorKind } from './errorKind';
import { ApiClientError, parseResponse } from './parseResponse';

function json(status: number, body: unknown): Response {
  return new Response(JSON.stringify(body), { status, headers: { 'content-type': 'application/json' } });
}

function failure(status: number, code: string, details: unknown = null): Response {
  return json(status, {
    success: false,
    data: null,
    error: { code, message: '안내 문구', fieldErrors: null, details, traceId: '4f2a9c1e7b3d4a60' },
  });
}

async function errorOf(response: Response): Promise<ApiClientError> {
  const error = await parseResponse(response).catch((e: unknown) => e);
  expect(error).toBeInstanceOf(ApiClientError);
  return error as ApiClientError;
}

describe('parseResponse', () => {
  it('성공이면 data를 돌려준다', async () => {
    await expect(parseResponse(json(200, { success: true, data: { id: 1 }, error: null }))).resolves.toEqual({ id: 1 });
    await expect(parseResponse(json(200, { success: true, data: null, error: null }))).resolves.toBeNull();
  });

  it('실패면 오류 내용을 담아 던진다', async () => {
    const fieldErrors = [{ field: 'schedules[0].startAt', message: '시작 시각을 입력해 주세요.' }];
    const error = await errorOf(
      json(400, {
        success: false,
        data: null,
        error: { code: 'VALIDATION_FAILED', message: '확인해 주세요.', fieldErrors, details: null, traceId: 't1' },
      }),
    );

    expect(error).toMatchObject({
      status: 400,
      code: 'VALIDATION_FAILED',
      message: '확인해 주세요.',
      fieldErrors,
      details: null,
      traceId: 't1',
    });
  });

  it('이미 처리된 건은 현재 상태를 함께 준다', async () => {
    const error = await errorOf(failure(409, 'ALREADY_PROCESSED', { currentStatus: 'APPROVED' }));

    expect(error.details).toEqual({ currentStatus: 'APPROVED' });
    expect(errorKind(error)).toBe('alreadyProcessed');
  });
});

describe('errorKind', () => {
  it.each([
    [401, 'UNAUTHENTICATED', 'login'],
    [403, 'FORBIDDEN', 'forbidden'],
    [403, 'CSRF_INVALID', 'csrfRetry'],
    [404, 'NOT_FOUND', 'notFound'],
    [409, 'CONFLICT_MODIFIED', 'conflictModified'],
    [413, 'IMAGE_TOO_LARGE', 'tooLarge'],
    [500, 'TEMPORARY_ERROR', 'temporary'],
    [503, 'TEMPORARY_ERROR', 'temporary'],
    [400, 'VALIDATION_FAILED', 'message'],
    [422, 'BOOKING_CAPACITY_EXCEEDED', 'message'],
  ])('%i %s → %s', async (status, code, kind) => {
    expect(errorKind(await errorOf(failure(status, code)))).toBe(kind);
  });

  it.each([
    [401, '', 'login'],
    [403, '', 'forbidden'],
    [404, '<!DOCTYPE html><html></html>', 'notFound'],
    [413, '', 'tooLarge'],
    [502, '', 'temporary'],
    [404, '{"message":"다른 모양의 JSON"}', 'notFound'],
    [200, '<html></html>', 'temporary'],
  ])('래퍼가 아닌 응답 %i은 상태 코드만으로 판단한다', async (status, body, kind) => {
    const error = await errorOf(new Response(body, { status }));

    expect(error.code).toBeNull();
    expect(errorKind(error)).toBe(kind);
  });

  it('응답이 없으면 일시 오류다', () => {
    expect(errorKind(new TypeError('Failed to fetch'))).toBe('temporary');
  });
});
