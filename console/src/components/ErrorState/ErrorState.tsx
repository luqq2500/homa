import { useI18n } from '@/i18n';
import styles from './ErrorState.module.css';

type Props = {
  /** Without it the person can only wait or leave; with it they can try again from here. */
  onRetry?: () => void;
};

/** What went wrong in plain words, and how to recover. */
export function ErrorState({ onRetry }: Props) {
  const { t } = useI18n();
  return (
    <section className={styles.error} role="alert">
      <h2 className={styles.title}>{t('states.error.title')}</h2>
      <p className={styles.description}>{t('states.error.description')}</p>
      {onRetry && (
        <button type="button" className={styles.retry} onClick={onRetry}>
          {t('states.error.retry')}
        </button>
      )}
    </section>
  );
}
