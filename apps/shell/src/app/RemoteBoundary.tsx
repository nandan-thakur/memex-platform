import { Component, Suspense, type ErrorInfo, type ReactNode } from 'react';

interface State { failed: boolean }

/** Keeps the shell alive when a remote is down or fails to load. */
export class RemoteBoundary extends Component<{ name: string; children: ReactNode }, State> {
  override state: State = { failed: false };

  static getDerivedStateFromError(): State {
    return { failed: true };
  }

  override componentDidCatch(error: Error, info: ErrorInfo) {
    console.error(`Remote "${this.props.name}" failed`, error, info.componentStack);
  }

  override render() {
    if (this.state.failed) {
      return (
        <div className="remote-error" role="alert">
          <h2>The {this.props.name} module is unavailable</h2>
          <p className="muted">It could not be loaded. Check that it is running, then reload.</p>
          <button className="theme-toggle" onClick={() => this.setState({ failed: false })}>Retry</button>
        </div>
      );
    }
    return (
      <Suspense fallback={<p className="muted remote-loading">Loading {this.props.name}...</p>}>
        {this.props.children}
      </Suspense>
    );
  }
}
