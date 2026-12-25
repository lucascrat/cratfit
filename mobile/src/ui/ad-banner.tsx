import { View } from 'react-native';
import { BannerAd, BannerAdSize } from 'react-native-google-mobile-ads';
import { useEffect, useState } from 'react';

import { ADS_SUPPORTED, BANNER_UNIT, startAds } from '@/monetization/ads';
import { useWallet } from '@/monetization/wallet';

/** Banner no meio das listas. Premium não vê. */
export function AdBanner() {
  const wallet = useWallet();
  const [ready, setReady] = useState(false);
  useEffect(() => { void startAds().then(setReady); }, []);
  if (!ADS_SUPPORTED || !ready || !wallet || wallet.premium) return null;
  return (
    <View style={{ alignItems: 'center', overflow: 'hidden' }}>
      <BannerAd unitId={BANNER_UNIT} size={BannerAdSize.MEDIUM_RECTANGLE} />
    </View>
  );
}
