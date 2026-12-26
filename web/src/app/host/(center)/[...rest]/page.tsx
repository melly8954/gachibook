import { notFound } from 'next/navigation';

/** 없는 주소도 영역의 레이아웃 안에서 E-01을 보이게 하는 경로 (001 research R15) */
export default function Page() {
  notFound();
}
