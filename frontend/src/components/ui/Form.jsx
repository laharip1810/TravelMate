import { useId } from 'react';

export function Field({ label, error, hint, children, className = '', htmlFor }) {
  return (
    <div className={`field ${className}`}>
      {label && <label htmlFor={htmlFor}>{label}</label>}
      {children}
      {error ? <span className="field-error">{error}</span> : hint && <span className="field-hint">{hint}</span>}
    </div>
  );
}

export function Input({ label, error, hint, className = '', ...rest }) {
  const id = useId();
  return (
    <Field label={label} error={error} hint={hint} className={className} htmlFor={id}>
      <input id={id} className={`input ${error ? 'invalid' : ''}`} aria-invalid={!!error} {...rest} />
    </Field>
  );
}

export function Select({ label, error, hint, options = [], placeholder, className = '', ...rest }) {
  const id = useId();
  return (
    <Field label={label} error={error} hint={hint} className={className} htmlFor={id}>
      <select id={id} className={`select ${error ? 'invalid' : ''}`} aria-invalid={!!error} {...rest}>
        {placeholder !== undefined && <option value="">{placeholder}</option>}
        {options.map((o) => {
          const opt = typeof o === 'string' ? { value: o, label: o } : o;
          return <option key={opt.value} value={opt.value}>{opt.label}</option>;
        })}
      </select>
    </Field>
  );
}

export function Textarea({ label, error, hint, className = '', ...rest }) {
  const id = useId();
  return (
    <Field label={label} error={error} hint={hint} className={className} htmlFor={id}>
      <textarea id={id} className={`textarea ${error ? 'invalid' : ''}`} aria-invalid={!!error} {...rest} />
    </Field>
  );
}

export function Checkbox({ label, ...rest }) {
  return <label className="check"><input type="checkbox" {...rest} /> {label}</label>;
}

/** Multi-select chips used for interests and categories. */
export function ChipSelect({ options, value = [], onChange, format = (x) => x }) {
  const toggle = (o) => onChange(value.includes(o) ? value.filter((v) => v !== o) : [...value, o]);
  return (
    <div className="tag-list">
      {options.map((o) => (
        <button type="button" key={o} className={`chip ${value.includes(o) ? 'active' : ''}`} onClick={() => toggle(o)} aria-pressed={value.includes(o)}>
          {format(o)}
        </button>
      ))}
    </div>
  );
}
