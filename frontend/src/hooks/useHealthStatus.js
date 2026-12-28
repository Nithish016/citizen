import { usePlatform } from '../context/PlatformContext';

export function useHealthStatus() {
  return usePlatform();
}
