/** Desenho do percurso (sem mapa de fundo). */
import { useState } from 'react';
import { View } from 'react-native';
import Svg, { Circle, Polyline } from 'react-native-svg';

import { colors, radius } from '@/theme';

export function RouteDrawing({ points }: { points: { lat: number; lng: number }[] }) {
  const [width, setWidth] = useState(0);
  if (points.length < 2) return null;
  const height = 220, pad = 16;
  // corrige o encolhimento da longitude conforme a latitude
  const k = Math.cos((points[0].lat * Math.PI) / 180);
  const xs = points.map((p) => p.lng * k), ys = points.map((p) => p.lat);
  const minX = xs.reduce((a, b) => Math.min(a, b)), maxX = xs.reduce((a, b) => Math.max(a, b));
  const minY = ys.reduce((a, b) => Math.min(a, b)), maxY = ys.reduce((a, b) => Math.max(a, b));
  const scale = Math.min((width - 2 * pad) / Math.max(maxX - minX, 1e-6), (height - 2 * pad) / Math.max(maxY - minY, 1e-6));
  const xy = (i: number) => [
    (width - (maxX - minX) * scale) / 2 + (xs[i] - minX) * scale,
    (height - (maxY - minY) * scale) / 2 + (maxY - ys[i]) * scale,
  ];
  const start = xy(0), end = xy(points.length - 1);
  return (
    <View onLayout={(e) => setWidth(e.nativeEvent.layout.width)} style={{ height, backgroundColor: colors.mint, borderRadius: radius.medium }}>
      {width > 0 && (
        <Svg width={width} height={height}>
          <Polyline points={points.map((_, i) => xy(i).join(',')).join(' ')} fill="none" stroke={colors.primary} strokeWidth={4} strokeLinejoin="round" strokeLinecap="round" />
          <Circle cx={start[0]} cy={start[1]} r={6} fill={colors.primaryDeep} />
          <Circle cx={end[0]} cy={end[1]} r={6} fill={colors.error} />
        </Svg>
      )}
    </View>
  );
}
