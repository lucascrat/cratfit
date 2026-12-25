import { Image } from 'expo-image';
import { StyleSheet, Text, View } from 'react-native';

import { colors } from '@/theme';

export function Avatar({ url, name, size = 40 }: { url?: string | null; name?: string | null; size?: number }) {
  const round = { width: size, height: size, borderRadius: size / 2 };
  if (url) return <Image source={url} style={round} />;
  return (
    <View style={[round, styles.empty]}>
      <Text style={[styles.initial, { fontSize: size * 0.4 }]}>{(name || '?').trim().charAt(0).toUpperCase()}</Text>
    </View>
  );
}

const styles = StyleSheet.create({
  empty: { backgroundColor: colors.primarySoft, alignItems: 'center', justifyContent: 'center' },
  initial: { fontWeight: '700', color: colors.primaryDeep },
});
