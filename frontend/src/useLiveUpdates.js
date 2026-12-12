import { useEffect, useState } from 'react';
import { Client } from '@stomp/stompjs';
import { getWsUrl } from './api';

const MAX_LOGS = 100;

/**
 * Connects to the backend over WebSocket (STOMP) and keeps the latest
 * status and activity log in React state.
 */
export function useLiveUpdates(initialLogs = []) {
  const [status, setStatus] = useState(null);
  const [logs, setLogs] = useState(initialLogs);
  const [connected, setConnected] = useState(false);

  useEffect(() => {
    const client = new Client({
      brokerURL: getWsUrl(),
      reconnectDelay: 3000,
      onConnect: () => {
        setConnected(true);
        client.subscribe('/topic/status', (msg) => setStatus(JSON.parse(msg.body)));
        client.subscribe('/topic/logs', (msg) => {
          const event = JSON.parse(msg.body);
          setLogs((prev) => {
            // a SYSTEM "Session started" or "System reset" message clears old lines
            if (event.type === 'SYSTEM' && /started|reset/i.test(event.message)) return [event];
            return [event, ...prev].slice(0, MAX_LOGS);
          });
        });
      },
      onDisconnect: () => setConnected(false),
      onWebSocketClose: () => setConnected(false),
    });
    client.activate();
    return () => client.deactivate();
  }, []);

  return { status, setStatus, logs, setLogs, connected };
}
