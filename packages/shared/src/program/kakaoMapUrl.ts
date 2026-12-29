/**
 * 카카오맵의 길찾기 주소. 좌표를 모르면 도로명주소로 검색한 화면이다 (007 research R7)
 *
 * 상세 주소는 지도 업체에 보내지 않으므로 받지 않는다.
 */
export function kakaoMapUrl(roadAddress: string, position?: { latitude: number; longitude: number }): string {
  const name = encodeURIComponent(roadAddress);
  return position
    ? `https://map.kakao.com/link/to/${name},${position.latitude},${position.longitude}`
    : `https://map.kakao.com/link/search/${name}`;
}
