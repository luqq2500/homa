import styles from './EmptyState.module.css';

type Props = {
  /** Why there is nothing here, in the screen's own words. */
  title: string;
  description?: string;
  /** The one clear thing to do next. */
  action?: { label: string; onClick: () => void };
};

export function EmptyState({ title, description, action }: Props) {
  return (
    <section className={styles.empty}>
      <h2 className={styles.title}>{title}</h2>
      {description && <p className={styles.description}>{description}</p>}
      {action && (
        <button type="button" className={styles.action} onClick={action.onClick}>
          {action.label}
        </button>
      )}
    </section>
  );
}
