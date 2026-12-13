// Site-wide settings for the Kotlin Grand Tour course site.
// The repository URL is detected automatically on GitHub Actions; set it here for local builds.
const repo = process.env.GITHUB_REPOSITORY || 'varoonsahgal/kotlin-grand-tour';

export default {
  title: 'Kotlin Grand Tour',
  tagline: 'Five days from Java to idiomatic Kotlin.',
  description:
    'A five-day, hands-on Kotlin course for Java developers on Kotlin 2.5 and JDK 25: null safety, collections, ' +
    'data and sealed classes, extension functions and DSLs, errors as values, Java interop, coroutines and Flow, ' +
    'and a Ktor web service, all on one race-results app that grows every day.',
  repoUrl: `https://github.com/${repo}`,
  branch: process.env.GITHUB_REF_NAME || 'main',
  // Public address of the deployed site (no trailing slash). Set by the Pages workflow; used for social-preview URLs.
  url: (process.env.SITE_URL || '').replace(/\/$/, ''),
  // Shown in the footer and on the home page.
  jdk: '25 LTS',
  kotlin: '2.5.0',
  // localStorage key prefix: keep it different from any other course site on the same github.io origin.
  storagePrefix: 'kgt-',

  // A five-day stage race. `roast` is the day's colour key (CSS class `roast-<key>`): the name is kept from the
  // engine this site grew from.
  days: [
    {
      n: 1, roast: 'purple', title: 'Prologue', subtitle: 'Kotlin basics and null safety',
      blurb: 'Clip in: run Kotlin in IntelliJ IDEA and VS Code, write your first functions, parse real race results without a single NullPointerException, and let collections do the counting.',
    },
    {
      n: 2, roast: 'green', title: 'Rolling Hills', subtitle: 'Modelling with types',
      blurb: 'Give the race a shape: value classes, enums, data classes and sealed types that make wrong states impossible, then the four jersey classifications and the tests that pin them down.',
    },
    {
      n: 3, roast: 'polka', title: 'The Mountains', subtitle: 'Idiomatic Kotlin',
      blurb: 'The climbs that make Kotlin feel like Kotlin: extension functions, a type-safe route-book DSL, errors you can see instead of exceptions, and Java and Kotlin calling each other.',
    },
    {
      n: 4, roast: 'orange', title: 'Time Trial', subtitle: 'Coroutines and Flow',
      blurb: 'Race the clock: suspend functions, structured concurrency, timeouts and cancellation, then a live race feed with Flow, all tested in virtual time.',
    },
    {
      n: 5, roast: 'yellow', title: 'Final Stage', subtitle: 'Kotlin on the server',
      blurb: 'Bring it home: a Ktor web service with JSON, a live stream of the race and jury corrections, then the Queen Stage capstone that ties the whole week together.',
    },
  ],

  // The first sentence of the home page's race calendar.
  menuIntro: 'Five days, thirteen stages: from your first val to a live web service.',

  kinds: {
    handout: { label: 'Road book', icon: '📖' },
    lab: { label: 'Stage', icon: '🚴' },
    howto: { label: 'Team car', icon: '🔧' },
  },

  // Rider ranks, earned with lessons completed (`at` = lessons needed; the last rank needs every lesson).
  // assets/js/site.js keeps the same list for the toasts; test/ranks.test.mjs checks they match.
  ranks: [
    { at: 0, icon: '🎟️', name: 'Roadside fan', blurb: 'Cowbell ready, waiting for the peloton.' },
    { at: 1, icon: '🚲', name: 'Club rider', blurb: "Clipped in: you've run your first Kotlin." },
    { at: 4, icon: '🧃', name: 'Domestique', blurb: 'Null safety and collections carry you through the flat stages.' },
    { at: 9, icon: '🟢', name: 'Sprinter', blurb: 'Day 2 done: data classes, sealed types and the four jerseys.' },
    { at: 13, icon: '⛰️', name: 'Climber', blurb: 'Day 3 done: DSLs, errors as values and Java interop.' },
    { at: 17, icon: '⏱️', name: 'Time triallist', blurb: 'Day 4 done: coroutines and Flow run like clockwork.' },
    { at: 'all', icon: '🟡', name: 'Yellow jersey', blurb: 'Every lesson complete, the Queen Stage included. Kotlin is your bike now.' },
  ],

  // Pages in content/pages that appear in the top navigation, in order.
  nav: [
    { slug: 'setup', label: 'Setup' },
    { slug: 'cheat-sheet', label: 'Cheat Sheet' },
    { slug: 'takeaways', label: 'Takeaways' },
    { slug: 'slides', label: 'Slides' },
    { slug: 'instructor', label: 'Instructor' },
  ],
};
