/** "Ao criar uma conta ou entrar, você concorda com..." e os links do site no idioma do app. */
import * as WebBrowser from 'expo-web-browser';
import { StyleSheet, Text, View } from 'react-native';

import { sitePage } from '@/api/client';
import { tr } from '@/i18n';
import { colors } from '@/theme';
import { Button } from './controls';

export const openSite = (path: string) => void WebBrowser.openBrowserAsync(sitePage(path));

export function TermsNotice() {
  return (
    <View style={{ alignItems: 'center' }}>
      <Text style={styles.text}>{tr('Ao criar uma conta ou entrar, você concorda com:')}</Text>
      <View style={{ flexDirection: 'row' }}>
        <Button kind="text" title={tr('Termos de uso')} onPress={() => openSite('/termos')} />
        <Button kind="text" title={tr('Privacidade')} onPress={() => openSite('/privacidade')} />
      </View>
    </View>
  );
}

const styles = StyleSheet.create({ text: { fontSize: 13, color: colors.inkSoft, textAlign: 'center' } });
