import { fireEvent, render, screen } from '@testing-library/react-native';
import { Linking } from 'react-native';

import { RichText } from './RichText';

const openURL = jest.spyOn(Linking, 'openURL').mockResolvedValue();

beforeEach(() => openURL.mockClear());

it('제목, 문단, 굵게, 줄바꿈을 그린다', async () => {
  await render(<RichText markdown={'# 이용약관\n\n**꼭** 확인\n다음 줄'} />);
  expect(screen.getByRole('header', { name: '이용약관' })).toBeTruthy();
  expect(screen.getByText('꼭 확인\n다음 줄')).toBeTruthy();
  expect(screen.getByText('꼭')).toBeTruthy();
});

it('번호 목록은 적힌 번호부터, 글머리 목록은 점으로 그린다', async () => {
  await render(<RichText markdown={'3. 가입\n4. 탈퇴\n   - 유예'} />);
  for (const text of ['3.', '가입', '4.', '탈퇴', '•', '유예']) {
    expect(screen.getByText(text)).toBeTruthy();
  }
});

it('표는 가로로 스크롤하는 상자 안에 머리줄과 칸을 그린다', async () => {
  await render(<RichText markdown={'| 항목 | 기간 |\n|---|---|\n| 이메일 | 7일 |'} />);
  expect(screen.getByLabelText('표').props.horizontal).toBe(true);
  for (const text of ['항목', '기간', '이메일', '7일']) {
    expect(screen.getByText(text)).toBeTruthy();
  }
});

it('허용한 주소만 링크로 연다', async () => {
  await render(<RichText markdown="[문의](mailto:help@example.com) [위험](javascript:alert(1))" />);
  await fireEvent.press(screen.getByText('문의'));
  expect(openURL).toHaveBeenCalledWith('mailto:help@example.com');

  await fireEvent.press(screen.getByText(/위험/));
  expect(openURL).toHaveBeenCalledTimes(1);
});

describe('본문 이미지 (010 research R6)', () => {
  const PHOTO = { imageId: 12, url: 'http://files.example/12.jpg', width: 800, height: 400 };

  it('목록에 있는 사진을 원래 비율로 그리고 설명을 읽어 준다', async () => {
    await render(<RichText markdown={'앞 ![시간표](image:12) 뒤\n\n![없음](image:99)'} images={[PHOTO]} />);
    const image = screen.getByRole('image', { name: '시간표' });
    expect(image.props.source).toEqual({ uri: PHOTO.url });
    expect(screen.getAllByRole('image')).toHaveLength(1);
    expect(screen.getByText('앞')).toBeTruthy();
    expect(screen.getByText('뒤')).toBeTruthy();
  });

  it('설명이 없으면 꾸밈 이미지라 읽지 않는다', async () => {
    await render(<RichText markdown="![](image:12)" images={[PHOTO]} />);
    expect(screen.queryByRole('image')).toBeNull();
    expect(screen.getByRole('image', { includeHiddenElements: true })).toBeTruthy();
  });

  it('사진 목록이 없는 약관은 전처럼 이미지를 보이지 않는다', async () => {
    await render(<RichText markdown={'본문\n\n![시간표](image:12)'} />);
    expect(screen.getByText('본문')).toBeTruthy();
    expect(screen.queryByRole('image', { includeHiddenElements: true })).toBeNull();
  });
});
