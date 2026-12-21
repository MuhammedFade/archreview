import { Client } from '@stomp/stompjs';
import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from 'react';
import { getToken } from './api';
import { useAuth } from './auth';

const RealtimeContext = createContext({ connected: false, subscribe: () => () => {} });

function socketUrl() {
  if (import.meta.env.VITE_WS_URL) return import.meta.env.VITE_WS_URL;
  const apiBase = import.meta.env.VITE_API_BASE_URL;
  const base = apiBase ? new URL(apiBase) : window.location;
  const protocol = base.protocol === 'https:' ? 'wss:' : 'ws:';
  return `${protocol}//${base.host}/ws`;
}

/**
 * One STOMP connection per signed-in user. Reviewers and admins hear about every request;
 * submitters hear about their own. Events only say what changed, so screens refetch over REST.
 */
export function RealtimeProvider({ children }) {
  const { user, isStaff } = useAuth();
  const listeners = useRef(new Set());
  const [connected, setConnected] = useState(false);

  useEffect(() => {
    if (!user) return undefined;
    const client = new Client({
      brokerURL: socketUrl(),
      connectHeaders: { Authorization: `Bearer ${getToken()}` },
      reconnectDelay: 5000,
      onConnect: () => {
        setConnected(true);
        const destination = isStaff ? '/topic/requests' : '/user/queue/requests';
        client.subscribe(destination, (message) => {
          const event = JSON.parse(message.body);
          listeners.current.forEach((fn) => fn(event));
        });
      },
      onWebSocketClose: () => setConnected(false),
      onStompError: () => setConnected(false),
    });
    client.activate();
    return () => {
      setConnected(false);
      client.deactivate();
    };
  }, [user, isStaff]);

  const subscribe = useCallback((fn) => {
    listeners.current.add(fn);
    return () => listeners.current.delete(fn);
  }, []);
  const value = useMemo(() => ({ subscribe, connected }), [subscribe, connected]);

  return <RealtimeContext.Provider value={value}>{children}</RealtimeContext.Provider>;
}

/** Calls handler for every request change event. Keep handler cheap; it runs for each event. */
export function useRequestEvents(handler) {
  const { subscribe } = useContext(RealtimeContext);
  const saved = useRef(handler);
  useEffect(() => {
    saved.current = handler;
  });
  useEffect(() => subscribe((event) => saved.current(event)), [subscribe]);
}

export function useRealtimeStatus() {
  return useContext(RealtimeContext).connected;
}
