import { describe, expect, it } from 'vitest';

import { parseRichText } from './parseRichText';
import type { RichBlock, RichImage, RichInline, RichText } from './types';

const text = (value: string, bold = false): RichText => ({ type: 'text', text: value, bold });
const paragraph = (...children: RichInline[]): RichBlock => ({ type: 'paragraph', children });
const BREAK: RichText = { type: 'break' };

describe('표시하는 서식 (003 research R5)', () => {
  it('제목과 문단', () => {
    expect(parseRichText('# 이용약관\n\n### 제1조 (목적)\n\n정합니다.')).toEqual([
      { type: 'heading', level: 1, children: [text('이용약관')] },
      { type: 'heading', level: 3, children: [text('제1조 (목적)')] },
      paragraph(text('정합니다.')),
    ]);
  });

  it('번호 목록과 그 안의 글머리 목록', () => {
    expect(parseRichText('3. 가입\n4. 탈퇴\n   - 유예\n')).toEqual([
      {
        type: 'list',
        ordered: true,
        start: 3,
        items: [
          [paragraph(text('가입'))],
          [
            paragraph(text('탈퇴')),
            { type: 'list', ordered: false, start: 1, items: [[paragraph(text('유예'))]] },
          ],
        ],
      },
    ]);
  });

  it('표', () => {
    expect(parseRichText('| 항목 | 기간 |\n|---|---:|\n| **이메일** | 7일 |\n| 이름 |')).toEqual([
      {
        type: 'table',
        align: ['left', 'right'],
        header: [[text('항목')], [text('기간')]],
        rows: [
          [[text('이메일', true)], [text('7일')]],
          [[text('이름')], []],
        ],
      },
    ]);
  });

  it('굵게와 줄바꿈', () => {
    expect(parseRichText('**꼭** 확인\n다음 줄  \n그다음 줄')).toEqual([
      paragraph(text('꼭', true), text(' 확인'), BREAK, text('다음 줄'), BREAK, text('그다음 줄')),
    ]);
  });

  it.each(['https://example.com/a?b=1', 'http://example.com', 'mailto:help@example.com', 'HTTPS://example.com'])(
    '링크 %s',
    (href) => {
      expect(parseRichText(`[문의 **하기**](${href})`)).toEqual([
        paragraph({ type: 'link', href, children: [text('문의 '), text('하기', true)] }),
      ]);
    },
  );
});

describe('표시하지 않는 내용', () => {
  it.each([
    '[글자](javascript:alert(1))',
    '[글자](JavaScript:alert(1))',
    '[글자](java&#10;script:alert(1))',
    '[글자](data:text/html,x)',
    '[글자](//example.com)',
    '[글자](/admin)',
  ])('허용하지 않은 주소는 글자만: %s', (source) => {
    expect(parseRichText(source)).toEqual([paragraph(text('글자'))]);
  });

  it('HTML 블록은 안의 글자까지 없앤다', () => {
    expect(parseRichText('앞\n\n<div onclick="x()">\n안의 글자\n</div>\n\n<script>\nalert(1)\n\nalert(2)\n</script>\n\n뒤')).toEqual([
      paragraph(text('앞')),
      paragraph(text('뒤')),
    ]);
  });

  it('문단 안의 태그는 태그만 없앤다', () => {
    expect(parseRichText('앞 <b onclick="x()">가운데</b> 뒤')).toEqual([paragraph(text('앞 가운데 뒤'))]);
  });

  it.each([
    ['script', '앞 <script>alert(1)</script>뒤', '앞 뒤'],
    ['style', '앞 <STYLE>p { color: red }</STYLE>뒤', '앞 뒤'],
    ['닫지 않은 script', '앞 <script>alert(1)', '앞 '],
    ['굵게 안에서 연 script', '앞 **<script>** alert(1)</script>뒤', '앞 뒤'],
  ])('문단 안의 %s는 안의 글자까지 없앤다', (_, source, expected) => {
    expect(parseRichText(source)).toEqual([paragraph(text(expected))]);
  });

  it('이미지는 설명까지 없앤다', () => {
    expect(parseRichText('![설명](https://example.com/a.png)\n\n앞![설명](https://example.com/a.png)뒤')).toEqual([
      paragraph(text('앞뒤')),
    ]);
  });

  it('기울임, 인용, 코드는 글자만 남긴다', () => {
    expect(parseRichText('*기울임*과 `코드`\n\n> 인용한 **글**\n\n```js\n첫 줄\n둘째 줄\n```\n\n---')).toEqual([
      paragraph(text('기울임과 코드')),
      paragraph(text('인용한 '), text('글', true)),
      paragraph(text('첫 줄'), BREAK, text('둘째 줄')),
    ]);
  });

  it('빈 본문은 빈 목록이다', () => {
    expect(parseRichText('')).toEqual([]);
  });
});

describe('본문 이미지 (010 research R6)', () => {
  const PHOTO: RichImage = { imageId: 12, url: 'https://files.example/12.jpg', width: 1600, height: 900 };
  const OTHER: RichImage = { imageId: 13, url: 'https://files.example/13.jpg', width: 800, height: 800 };
  const image = (photo: RichImage, alt = ''): RichBlock => ({ type: 'image', ...photo, alt });
  const parse = (source: string) => parseRichText(source, [PHOTO, OTHER]);

  it('혼자 있는 이미지는 설명과 함께 이미지 블록이 된다', () => {
    expect(parse('안내\n\n![연휴 운영 시간표](image:12)')).toEqual([
      paragraph(text('안내')),
      image(PHOTO, '연휴 운영 시간표'),
    ]);
  });

  it('문단 가운데의 이미지는 앞뒤 글을 따로 문단으로 나눈다', () => {
    expect(parse('앞 **굵게**\n![](image:12)\n뒤![](image:13)')).toEqual([
      paragraph(text('앞 '), text('굵게', true)),
      image(PHOTO),
      paragraph(text('뒤')),
      image(OTHER),
    ]);
  });

  it('목록과 인용 안의 문단에서도 보인다', () => {
    expect(parse('- ![](image:12)\n\n> ![](image:13)')).toEqual([
      { type: 'list', ordered: false, start: 1, items: [[image(PHOTO)]] },
      image(OTHER),
    ]);
  });

  it.each([
    ['제목', '# 제목![설명](image:12)', [{ type: 'heading', level: 1, children: [text('제목')] }]],
    [
      '표',
      '| 칸![설명](image:12) |\n|---|\n| ![설명](image:12) |',
      [{ type: 'table', align: ['left'], header: [[text('칸')]], rows: [[[]]] }],
    ],
    [
      '링크',
      '[글![설명](image:12)](https://example.com)',
      [paragraph({ type: 'link', href: 'https://example.com', children: [text('글')] })],
    ],
    ['허용하지 않은 링크', '[글![설명](image:12)](/admin)', [paragraph(text('글'))]],
    ['script', '앞 <script>![설명](image:12)</script>', [paragraph(text('앞 '))]],
  ])('%s 안의 이미지는 보이지 않는다', (_, source, expected) => {
    expect(parse(source)).toEqual(expected);
  });

  it.each([
    '![](https://example.com/a.jpg)',
    '![](image:99)',
    '![](image:99999999999999999999999)',
    '![](image:)',
    '![](image:12a)',
    '![a][1]\n\n[1]: image:12',
  ])('바깥 주소, 목록에 없는 번호, 다른 표기는 보이지 않는다: %s', (source) => {
    expect(parse(source)).toEqual([]);
  });

  it('사진 목록을 넘기지 않는 약관은 이미지를 보이지 않는다', () => {
    expect(parseRichText('앞\n![설명](image:12)뒤')).toEqual([paragraph(text('앞'), BREAK, text('뒤'))]);
  });
});
