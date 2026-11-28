import { render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import AdminApp from './app';

describe('AdminApp', () => {
  it('renders', () => {
    render(<MemoryRouter><AdminApp /></MemoryRouter>);
    expect(screen.getByText(/Admin remote placeholder/)).toBeInTheDocument();
  });
});
