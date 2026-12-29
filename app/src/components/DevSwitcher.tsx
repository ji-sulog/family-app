import { MemberSwitcher } from './MemberSwitcher';

/** 개발용. 배포판에는 들어가지 않고, 서버에도 local 프로필에만 있다. */
export const DevSwitcher = () => <MemberSwitcher label="개발용" path="/api/local" />;
