import { TERMS_KINDS } from '@gachibook/shared';
import { redirect } from 'next/navigation';

/** 종류를 고르지 않으면 이용약관 (003 screens 1장) */
export default function Page() {
  redirect(`/terms/${TERMS_KINDS[0].slug}`);
}
