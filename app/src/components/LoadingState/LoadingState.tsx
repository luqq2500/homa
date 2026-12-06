import { useI18n } from '@/i18n';
import styles from './LoadingState.module.css';

/** Work is happening. The skeleton holds the place of the content; the label is for screen readers. */
export function LoadingState() {
  const { t } = useI18n();
  return (
    <div className={styles.loading} role="status" aria-busy="true">
      <span className={styles.bar} aria-hidden="true" />
      <span className={styles.bar} aria-hidden="true" />
      <span className={styles.label}>{t('states.loading.label')}</span>
    </div>
  );
}
