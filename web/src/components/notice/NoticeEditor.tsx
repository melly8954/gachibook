'use client';

import { errorKind, STATUS_LABELS, type ApiClientError } from '@gachibook/shared';
import { useQuery } from '@tanstack/react-query';
import { useId, useState } from 'react';

import { NOTICE_TONES } from '@/components/display/noticeStatusTone';
import { StatusBadge } from '@/components/display/StatusBadge';
import { Forbidden } from '@/components/error/Forbidden';
import { ConfirmDialog } from '@/components/feedback/ConfirmDialog';
import { ConflictNotice, isConflict } from '@/components/feedback/ConflictNotice';
import { useToast } from '@/components/feedback/Toast';
import { LeaveScope, useReplaceAfterSave } from '@/components/form/LeaveScope';
import { PageHeader } from '@/components/layout/PageHeader';
import { QueryView } from '@/components/list/QueryView';
import { Button } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';
import { useActionError } from '@/lib/api/useActionError';

import { NOTICES_API, NOTICES_PATH, type AdminNotice } from './adminNotice';
import { isUnpublished, NoticeForm, noticeStatusLabel, toNoticeValues } from './NoticeForm';

const BACK = { crumb: 'CMS', back: { href: NOTICES_PATH, label: '공지' } };

/** A-19 공지 등록. 등록하면 그 공지의 수정 화면으로 간다 */
export function NoticeCreate() {
  return (
    <LeaveScope>
      <Create />
    </LeaveScope>
  );
}

function Create() {
  const toast = useToast();
  const replaceAfterSave = useReplaceAfterSave();
  // 양식은 서버 데이터 없이도 그려지므로, 권한이 없으면 긴 본문을 쓰기 전에 알림 (002 FR-003)
  const { error } = useQuery({
    queryKey: [NOTICES_API, 'access'],
    queryFn: () => apiFetch(`${NOTICES_API}?page=1&size=10`),
  });
  if (error && errorKind(error) === 'forbidden') {
    return <Forbidden />;
  }
  return (
    <>
      <PageHeader title="공지 작성" {...BACK} />
      <NoticeForm
        onSave={async (json) => {
          const { id } = await apiFetch<AdminNotice>(NOTICES_API, { method: 'POST', json });
          toast.success('공지를 저장했습니다.');
          replaceAfterSave(`${NOTICES_PATH}/${id}`);
        }}
      />
    </>
  );
}

/** A-19 공지 상세·수정 */
export function NoticeEdit({ id }: { id: string }) {
  const api = `${NOTICES_API}/${id}`;
  const query = useQuery({ queryKey: [api], queryFn: () => apiFetch<AdminNotice>(api) });
  return (
    <LeaveScope>
      <QueryView query={query} fresh>
        {(notice) => <Editor api={api} initial={notice} />}
      </QueryView>
    </LeaveScope>
  );
}

type Action = 'hide' | 'show' | 'delete';

function Editor({ api, initial }: { api: string; initial: AdminNotice }) {
  const toast = useToast();
  const showActionError = useActionError();
  const replaceAfterSave = useReplaceAfterSave();
  // 화면에서 본 버전으로 저장해야 다른 사용자의 수정을 덮지 않으므로, 이 화면이 저장하거나 불러온 값만 씀
  const [notice, setNotice] = useState(initial);
  const [pending, setPending] = useState<Action | 'reload' | null>(null);
  const [conflict, setConflict] = useState<ApiClientError | null>(null);
  const [confirming, setConfirming] = useState(false);
  /** 최신 내용으로 양식을 새로 그린 횟수 */
  const [reloads, setReloads] = useState(0);
  const { version } = notice;
  // 010 FR-003: 알림이 나가기 전에 숨긴 운영 안내는 다시 보일 때 알림을 보냄
  const alertsWhenShown = notice.status === 'HIDDEN' && notice.notifyDue;
  const alertHintId = useId();

  const process = async (action: Action, work: () => Promise<void>) => {
    setPending(action);
    try {
      await work();
      setConflict(null);
    } catch (error) {
      if (isConflict(error)) {
        setConflict(error);
      } else {
        showActionError(error);
      }
    } finally {
      setPending(null);
      setConfirming(false);
    }
  };
  const changeVisibility = (action: 'hide' | 'show', done: string) =>
    process(action, async () => {
      setNotice(await apiFetch<AdminNotice>(`${api}/${action}`, { method: 'POST', json: { version } }));
      toast.success(done);
    });
  const remove = () =>
    process('delete', async () => {
      await apiFetch(`${api}?version=${version}`, { method: 'DELETE' });
      toast.success('공지를 삭제했습니다.');
      replaceAfterSave(NOTICES_PATH);
    });

  const readLatest = async () => {
    const latest = await apiFetch<AdminNotice>(api);
    setNotice(latest);
    return latest;
  };
  const reload = async () => {
    setPending('reload');
    try {
      await readLatest();
      setConflict(null);
      setReloads((count) => count + 1);
    } catch (error) {
      showActionError(error);
    } finally {
      setPending(null);
    }
  };

  return (
    <>
      <PageHeader
        title="공지 수정"
        {...BACK}
        actions={
          <>
            <span className="flex items-center">
              <StatusBadge tone={NOTICE_TONES[notice.status]} label={STATUS_LABELS.notice[notice.status]} />
            </span>
            {isUnpublished(notice) && (
              <Button disabled={pending !== null} onClick={() => setConfirming(true)}>
                삭제
              </Button>
            )}
            {notice.status === 'PUBLISHED' && (
              <Button
                disabled={pending !== null}
                loading={pending === 'hide'}
                onClick={() => void changeVisibility('hide', '공지를 숨겼습니다.')}
              >
                숨김
              </Button>
            )}
            {alertsWhenShown && (
              <p id={alertHintId} className="flex items-center text-admin-caption text-text-muted">
                다시 보이게 하면 대상 회원에게 알림이 갑니다.
              </p>
            )}
            {notice.status === 'HIDDEN' && (
              <Button
                aria-describedby={alertsWhenShown ? alertHintId : undefined}
                disabled={pending !== null}
                loading={pending === 'show'}
                onClick={() => void changeVisibility('show', '공지를 다시 보이게 했습니다.')}
              >
                다시 보이기
              </Button>
            )}
          </>
        }
      />
      {conflict && (
        <div className="mb-5">
          <ConflictNotice
            error={conflict}
            statusLabel={noticeStatusLabel}
            loading={pending === 'reload'}
            onReload={() => void reload()}
          />
        </div>
      )}
      <NoticeForm
        key={reloads}
        notice={notice}
        onSave={async (json) => {
          const saved = await apiFetch<AdminNotice>(api, { method: 'PUT', json: { ...json, version } });
          setNotice(saved);
          setConflict(null);
          toast.success('공지를 저장했습니다.');
          return toNoticeValues(saved);
        }}
        onReload={async () => toNoticeValues(await readLatest())}
      />
      <ConfirmDialog
        open={confirming}
        title="공지를 삭제하시겠습니까?"
        confirmLabel="공지 삭제"
        pending={pending === 'delete'}
        onConfirm={() => void remove()}
        onClose={() => setConfirming(false)}
      >
        <p className="font-bold wrap-anywhere text-text">{notice.title}</p>
        <p>삭제한 공지는 되돌릴 수 없습니다.</p>
      </ConfirmDialog>
    </>
  );
}
