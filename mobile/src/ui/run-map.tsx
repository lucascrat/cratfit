/** Mapa do percurso. No Android precisa da chave do Google Maps; sem ela, mostra só o desenho. */
import Constants from 'expo-constants';
import { useEffect, useRef } from 'react';
import { Platform, View, type StyleProp, type ViewStyle } from 'react-native';
import MapView, { Marker, Polyline } from 'react-native-maps';

import { colors } from '@/theme';
import { RouteDrawing } from '@/ui/route';

type Point = { lat: number; lng: number };
const hasMap = Platform.OS === 'ios' || Constants.expoConfig?.extra?.hasMapsKey === true;
const coord = (p: Point) => ({ latitude: p.lat, longitude: p.lng });

export function RunMap({ points, live, here, style }: { points: Point[]; live?: boolean; here?: Point | null; style?: StyleProp<ViewStyle> }) {
  const map = useRef<MapView>(null);
  const last = points[points.length - 1] ?? here;

  useEffect(() => {
    if (live && last) map.current?.animateCamera({ center: coord(last), zoom: 17, altitude: 800 }, { duration: 500 });
  }, [live, last]);

  if (!hasMap) return <View style={style}><RouteDrawing points={points} /></View>;
  if (!last) return <View style={[style, { backgroundColor: colors.mint }]} />;

  const fit = () => { if (!live && points.length > 1) map.current?.fitToCoordinates(points.map(coord), { edgePadding: { top: 40, right: 40, bottom: 40, left: 40 }, animated: false }); };
  return (
    <View style={[{ overflow: 'hidden' }, style]}>
      <MapView ref={map} style={{ flex: 1 }} onMapReady={fit} showsUserLocation={live} showsMyLocationButton={false} toolbarEnabled={false}
        initialRegion={{ ...coord(last), latitudeDelta: 0.005, longitudeDelta: 0.005 }}>
        {points.length > 1 && <Polyline coordinates={points.map(coord)} strokeColor={colors.primary} strokeWidth={5} />}
        {!live && points.length > 1 && <Marker coordinate={coord(points[0])} pinColor="green" />}
        {!live && points.length > 1 && <Marker coordinate={coord(points[points.length - 1])} />}
      </MapView>
    </View>
  );
}
