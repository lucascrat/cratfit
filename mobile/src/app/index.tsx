import { Redirect } from 'expo-router';

import { useAuth } from '@/auth/auth';

/** Explicit entry point: prevents Expo Router from picking another root route (e.g. /admin). */
export default function IndexRoute() {
  const { user } = useAuth();
  return <Redirect href={user ? '/(tabs)' : '/login'} />;
}
