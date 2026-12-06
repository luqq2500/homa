const fromThePipeline = process.env.NEXT_PUBLIC_API_URL;

// One build per environment: the pipeline names the API this build talks to, and a production build without it is a pipeline bug.
if (!fromThePipeline && process.env.NODE_ENV === 'production') {
  throw new Error('NEXT_PUBLIC_API_URL must be set for a production build');
}

/** The API this build talks to. Public: anything in the bundle is. */
export const API_URL: string = fromThePipeline ?? 'http://localhost:8080';
