export default function ErrorBanner({ message }: { message: string | null }) {
  if (!message) return null;
  return <div className="alert" role="alert">{message}</div>;
}
