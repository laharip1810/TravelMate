import { Link } from 'react-router-dom';
import { Compass } from 'lucide-react';
import { EmptyState } from '../../components/ui/primitives';

export default function NotFound() {
  return (
    <div className="container section">
      <EmptyState icon={Compass} title="This page took a detour" action={<Link to="/" className="btn btn-primary">Back to home</Link>}>
        We couldn't find the page you were looking for.
      </EmptyState>
    </div>
  );
}
