/** 카카오 JavaScript SDK에서 쓰는 부분만 적은 타입. 지도 SDK(`window.kakao`)와 다른 파일이다 */
type KakaoSdk = {
  init(key: string): void;
  isInitialized(): boolean;
  Share: { sendScrap(options: { requestUrl: string }): void };
};

const SDK = {
  src: 'https://t1.kakaocdn.net/kakao_js_sdk/2.8.5/kakao.min.js',
  integrity: 'sha384-v6JKY3z4FUkWq21oZDHZe74YvuPk/WUrVLrDHTBojHXClOSa3iXy7sCXPY1jkFbj',
};
const KEY = process.env.NEXT_PUBLIC_KAKAO_MAP_KEY;

/** 키가 없으면 카카오톡으로 보낼 수 없다 */
export const canShareToKakao = Boolean(KEY);

let loading: Promise<KakaoSdk> | null = null;

/** SDK를 한 번만 불러온다. 실패하면 다음에 다시 시도한다 */
export function loadKakaoShare(): Promise<KakaoSdk> {
  loading ??= new Promise<KakaoSdk>((resolve, reject) => {
    const script = document.createElement('script');
    script.src = SDK.src;
    script.integrity = SDK.integrity;
    script.crossOrigin = 'anonymous';
    script.onload = () => {
      const { Kakao } = window as unknown as { Kakao: KakaoSdk };
      if (!Kakao.isInitialized()) {
        Kakao.init(KEY!);
      }
      resolve(Kakao);
    };
    script.onerror = () => {
      loading = null;
      script.remove();
      reject(new Error('카카오 SDK를 받지 못함'));
    };
    document.head.append(script);
  });
  return loading;
}

/** 주소만 넘긴다. 카카오가 그 화면의 메타 태그를 읽어 메시지를 만든다 (007 research R12) */
export async function shareToKakao(url: string): Promise<void> {
  const { Share } = await loadKakaoShare();
  Share.sendScrap({ requestUrl: url });
}
