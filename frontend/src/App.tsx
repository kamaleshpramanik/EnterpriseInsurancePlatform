import React, { useEffect, useState } from 'react';

export default function App() {
  const [policyStatus, setPolicyStatus] = useState('Checking...');
  const [analyticsStatus, setAnalyticsStatus] = useState('Checking...');

  useEffect(() => {
    fetch('/api/actuator/health')
      .then((res) => res.json())
      .then((data) => setPolicyStatus(data.status || 'UP'))
      .catch(() => setPolicyStatus('Unreachable (or CORS blocked)'));

    fetch('/pricing/health/')
      .then((res) => res.json())
      .then((data) => setAnalyticsStatus(data.status || 'UP'))
      .catch(() => setAnalyticsStatus('Unreachable (or CORS blocked)'));
  }, []);

  return (
    <div style={{ fontFamily: 'sans-serif', padding: '2rem' }}>
      <h1>Enterprise Insurance Platform</h1>
      <ul>
        <li>
          <strong>Core Policy Service (8080):</strong> {policyStatus}
        </li>
        <li>
          <strong>Analytics Pricing Service (8000):</strong> {analyticsStatus}
        </li>
      </ul>
    </div>
  );
}