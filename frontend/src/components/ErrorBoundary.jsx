import { Component } from 'react';
import { AlertTriangle, RefreshCw } from 'lucide-react';
import api from '../services/api';

export default class ErrorBoundary extends Component {
  constructor(props) {
    super(props);
    this.state = { hasError: false, message: '' };
  }

  static getDerivedStateFromError(error) {
    return {
      hasError: true,
      message: error?.message || 'An unexpected UI error occurred.',
    };
  }

  componentDidCatch(error) {
    try {
      const route = typeof window !== 'undefined' ? window.location.pathname : '/';
      api
        .post('/monitoring/client-event', {
          eventType: 'FRONTEND_RUNTIME_ERROR',
          route,
          errorName: error?.name || 'ReactRenderError',
        })
        .catch(() => {});
    } catch {
      // Telemetry must never throw
    }
  }

  render() {
    if (this.state.hasError) {
      return (
        <div className="glass-card p-8 max-w-lg mx-auto my-10 text-center space-y-4">
          <div className="w-12 h-12 rounded-2xl bg-rose-500/15 border border-rose-500/30 flex items-center justify-center mx-auto">
            <AlertTriangle className="w-6 h-6 text-rose-400" />
          </div>
          <h2 className="font-display text-xl font-semibold text-white">
            Something went wrong
          </h2>
          <p className="text-sm text-slate-400">{this.state.message}</p>
          <button
            type="button"
            onClick={() => window.location.reload()}
            className="inline-flex items-center gap-2 px-4 py-2 rounded-xl bg-cyan-400 text-navy-950 text-xs font-semibold"
          >
            <RefreshCw className="w-4 h-4" /> Reload Application
          </button>
        </div>
      );
    }
    return this.props.children;
  }
}
