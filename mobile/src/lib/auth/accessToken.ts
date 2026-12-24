type ReadAccessToken = () => Promise<string | null>;

let read: ReadAccessToken = async () => null;

// TODO: expo-secure-store에 보관한 토큰 연결 (specs/004-member-account)
export const setAccessTokenReader = (reader: ReadAccessToken) => {
  read = reader;
};

export const readAccessToken = () => read();
