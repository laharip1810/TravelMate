import { createContext, useContext, useEffect, useState } from 'react';
import { miscApi } from '../api';

const defaults = {
  geminiConfigured: false, geminiModel: null, tileUrl: null, tileAttribution: null, reportingCurrency: 'INR',
  stateCount: 36, destinationCount: 0, dataNotice: null, loaded: false, reachable: true,
};
const ConfigContext = createContext(defaults);

/** Public, non-secret feature flags from the backend (which integrations are configured). */
export function ConfigProvider({ children }) {
  const [config, setConfig] = useState(defaults);
  useEffect(() => {
    miscApi.publicConfig()
      .then((c) => setConfig({ ...defaults, ...c, loaded: true }))
      .catch(() => setConfig({ ...defaults, loaded: true, reachable: false }));
  }, []);
  return <ConfigContext.Provider value={config}>{children}</ConfigContext.Provider>;
}

export const useConfig = () => useContext(ConfigContext);
