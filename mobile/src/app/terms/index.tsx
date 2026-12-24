import { Redirect } from 'expo-router';

/** 종류를 고르지 않으면 이용약관 (003 screens 1장) */
export default function TermsIndex() {
  return <Redirect href={{ pathname: '/terms/[type]', params: { type: 'service' } }} />;
}
