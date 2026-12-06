import { useI18n } from '@/i18n';
import styles from './OfflineState.module.css';

type Props = {
  onRetry?: () => void;
};

/** The device is offline: what is waiting, and that it will load when the connection is back. */
export function OfflineState({ onRetry }: Props) {
  const { t } = useI18n();
  return (
    <section className={styles.offline} role="status">
      <h2 className={styles.title}>{t('states.offline.title')}</h2>
      <p className={styles.description}>{t('states.offline.description')}</p>
      {onRetry && (
        <button type="button" className={styles.retry} onClick={onRetry}>
          {t('states.offline.retry')}
        </button>
      )}
    </section>
  );
}
