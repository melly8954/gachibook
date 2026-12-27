import { describe, expect, it } from 'vitest';

import { bodyImageIds, imageMarkdown } from './bodyImageIds';
import { parseRichText } from './parseRichText';

// 서버의 NoticeBodyImageTest와 같은 입력
describe('본문에서 사진 번호 찾기 (010 research R6)', () => {
  it('같은 사진은 한 번만 센다', () => {
    expect(bodyImageIds('안내\n\n![연휴 운영 시간표](image:12)\n\n![](image:7)![](image:12)')).toEqual([12, 7]);
  });

  it.each(['', '![](https://example.com/a.jpg)', '![a](<image:12>)', '![a][1]\n\n[1]: image:12', 'image:12'])(
    '정한 표기가 아니면 찾지 않는다: %s',
    (body) => {
      expect(bodyImageIds(body)).toEqual([]);
    },
  );
});

describe('본문에 넣을 이미지 표기', () => {
  it.each(['연휴 운영 시간표', '', '[필독] 1*2*3 _밑줄_ `코드` <b> &amp; 역\\슬래시'])('설명이 그대로 읽힌다: %s', (alt) => {
    const photo = { imageId: 12, url: 'https://files.example/12.jpg', width: 40, height: 30 };
    const markdown = imageMarkdown(12, alt);
    expect(bodyImageIds(markdown)).toEqual([12]);
    expect(parseRichText(markdown, [photo])).toEqual([{ type: 'image', ...photo, alt }]);
  });
});
