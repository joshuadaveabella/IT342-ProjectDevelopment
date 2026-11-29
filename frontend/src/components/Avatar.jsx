export default function Avatar({ name, url, size = 28 }) {
  const style = { width: size, height: size, fontSize: size * 0.45 };
  if (url) return <img className="avatar-sm" style={style} src={url} alt="" referrerPolicy="no-referrer" />;
  return <span className="avatar-sm placeholder" style={style} aria-hidden="true">{(name || '?')[0].toUpperCase()}</span>;
}
