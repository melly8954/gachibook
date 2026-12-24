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
