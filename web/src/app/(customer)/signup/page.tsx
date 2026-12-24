import { AccountPanel } from '@/components/member/AccountPanel';
import { GuestOnly } from '@/components/member/GuestOnly';

import { SignupForm } from './SignupForm';

/** C-08 회원가입 (004 FR-001, 003 FR-002) */
export default function Page() {
  return (
    <AccountPanel title="회원가입">
      <GuestOnly>
        <SignupForm />
      </GuestOnly>
    </AccountPanel>
  );
}
