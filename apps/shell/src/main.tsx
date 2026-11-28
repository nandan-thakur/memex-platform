// Module Federation needs an async boundary before React so shared singletons
// (react, react-router-dom, auth-client) are negotiated before first use.
import('./bootstrap');
