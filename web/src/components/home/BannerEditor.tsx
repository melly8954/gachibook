'use client';

import type { components } from '@gachibook/api-types';
import { STATUS_LABELS, type ApiClientError } from '@gachibook/shared';
import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';

import { homeStatusTone } from '@/components/display/homeStatusTone';
import { StatusBadge } from '@/components/display/StatusBadge';
import { ConfirmDialog } from '@/components/feedback/ConfirmDialog';
import { ConflictNotice, isConflict } from '@/components/feedback/ConflictNotice';
import { useToast } from '@/components/feedback/Toast';
import { LeaveScope, useReplaceAfterSave } from '@/components/form/LeaveScope';
import { PageHeader } from '@/components/layout/PageHeader';
import { QueryView } from '@/components/list/QueryView';
import { Button } from '@/components/ui/Button';
import { apiFetch } from '@/lib/api/client';
import { useActionError } from '@/lib/api/useActionError';

import { BANNERS_API, BANNERS_PATH, type AdminBanner } from './adminHome';
import { BannerForm, newBannerValues, toBannerValues } from './BannerForm';

const BACK = { crumb: 'CMS', back: { href: BANNERS_PATH, label: '배너' } };
const NEXT_ORDER_API = `${BANNERS_API}/next-order`;

/** A-16 배너 등록. 등록하면 그 배너의 수정 화면으로 간다 */
export function BannerCreate() {
  return (
    <LeaveScope>
      <Create />
    </LeaveScope>
  );
}

function Create() {
  const toast = useToast();
  const replaceAfterSave = useReplaceAfterSave();
  const query = useQuery({
    queryKey: [NEXT_ORDER_API],
    queryFn: () => apiFetch<components['schemas']['NextBannerOrder']>(NEXT_ORDER_API),
  });
  return (
    <QueryView query={query} fresh>
      {({ displayOrder }) => (
        <>
          <PageHeader title="배너 등록" {...BACK} />
          <BannerForm
            defaultValues={newBannerValues(displayOrder)}
            onSave={async (json) => {
              const { id } = await apiFetch<AdminBanner>(BANNERS_API, { method: 'POST', json });
              toast.success('배너를 저장했습니다.');
              replaceAfterSave(`${BANNERS_PATH}/${id}`);
            }}
          />
        </>
      )}
    </QueryView>
  );
}

/** A-16 배너 상세·수정 */
export function BannerEdit({ id }: { id: string }) {
  const api = `${BANNERS_API}/${id}`;
  const query = useQuery({ queryKey: [api], queryFn: () => apiFetch<AdminBanner>(api) });
  return (
    <LeaveScope>
      <QueryView query={query} fresh>
        {(banner) => <Editor api={api} initial={banner} />}
      </QueryView>
    </LeaveScope>
  );
}

function Editor({ api, initial }: { api: string; initial: AdminBanner }) {
  const toast = useToast();
  const showActionError = useActionError();
  const replaceAfterSave = useReplaceAfterSave();
  // 화면에서 본 버전으로 저장해야 다른 사용자의 수정을 덮지 않으므로, 이 화면이 저장하거나 불러온 값만 씀
  const [banner, setBanner] = useState(initial);
  const [pending, setPending] = useState<'delete' | 'reload' | null>(null);
  const [conflict, setConflict] = useState<ApiClientError | null>(null);
  const [confirming, setConfirming] = useState(false);
  /** 최신 내용으로 양식을 새로 그린 횟수 */
  const [reloads, setReloads] = useState(0);
  const { version } = banner;

  const readLatest = async () => {
    const latest = await apiFetch<AdminBanner>(api);
    setBanner(latest);
    return latest;
  };
  const process = async (action: 'delete' | 'reload', work: () => Promise<void>) => {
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
  const remove = () =>
    process('delete', async () => {
      await apiFetch(`${api}?version=${version}`, { method: 'DELETE' });
      toast.success('배너를 삭제했습니다.');
      replaceAfterSave(BANNERS_PATH);
    });
  const reload = () =>
    process('reload', async () => {
      await readLatest();
      setReloads((count) => count + 1);
    });

  return (
    <>
      <PageHeader
        title="배너 수정"
        {...BACK}
        actions={
          <>
            <span className="flex items-center">
              <StatusBadge tone={homeStatusTone(banner.status)} label={STATUS_LABELS.banner[banner.status]} />
            </span>
            <Button disabled={pending !== null} onClick={() => setConfirming(true)}>
              삭제
            </Button>
          </>
        }
      />
      {conflict && (
        <div className="mb-5">
          <ConflictNotice error={conflict} loading={pending === 'reload'} onReload={() => void reload()} />
        </div>
      )}
      <BannerForm
        key={reloads}
        defaultValues={toBannerValues(banner)}
        onSave={async (json) => {
          const saved = await apiFetch<AdminBanner>(api, { method: 'PUT', json: { ...json, version } });
          setBanner(saved);
          setConflict(null);
          toast.success('배너를 저장했습니다.');
          return toBannerValues(saved);
        }}
        onReload={async () => toBannerValues(await readLatest())}
      />
      <ConfirmDialog
        open={confirming}
        title="배너를 삭제하시겠습니까?"
        confirmLabel="배너 삭제"
        pending={pending === 'delete'}
        onConfirm={() => void remove()}
        onClose={() => setConfirming(false)}
      >
        <p className="font-bold wrap-anywhere text-text">{banner.altText}</p>
        <p>삭제한 배너는 되돌릴 수 없습니다.</p>
      </ConfirmDialog>
    </>
  );
}
