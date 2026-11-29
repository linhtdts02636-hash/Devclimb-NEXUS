// Dữ liệu mẫu cho tab Overview của trang hồ sơ người dùng (chỉ dùng ở frontend).
import { samplePuzzles } from './samplePuzzleData'

export const sampleProfileOverviewStats = {
  solvedPuzzles: 148,
  solvedBreakdown: '52 Easy · 68 Medium · 28 Hard',
  contestsEntered: 12,
  bestContestRank: '#4 in fpt-algo-club',
  acceptanceRate: '71.4%',
  acceptanceDetail: '294 accepted / 412 runs',
  streakDays: 19,
  longestStreak: 'Longest: 42 days',
}

// Tạo dữ liệu submission theo từng ngày trong năm để hiển thị trên vue3-calendar-heatmap.
function buildYearHeatmap(year, seed) {
  const entries = []
  const start = new Date(Date.UTC(year, 0, 1))
  const end = new Date(Date.UTC(year, 11, 31))
  let dayIndex = 0

  for (let d = new Date(start); d <= end; d.setUTCDate(d.getUTCDate() + 1)) {
    const hash = (dayIndex * 37 + seed * 13 + (dayIndex % 7) * 19) % 23
    let count = 0
    if (hash >= 19) count = 6
    else if (hash >= 15) count = 4
    else if (hash >= 11) count = 2
    else if (hash >= 8) count = 1

    if (count > 0) {
      entries.push({
        date: d.toISOString().slice(0, 10),
        count,
      })
    }
    dayIndex++
  }
  return entries
}

export const sampleProfileHeatmapYears = [2026, 2025, 2024]

export const sampleProfileHeatmapByYear = {
  2026: buildYearHeatmap(2026, 5),
  2025: buildYearHeatmap(2025, 11),
  2024: buildYearHeatmap(2024, 17),
}

// Lấy 6 puzzle gần đây từ bộ dữ liệu mẫu để hiển thị dạng 2 cột (3 hàng) dưới heatmap.
export const sampleRecentProfilePuzzles = samplePuzzles.slice(0, 6).map((puzzle) => ({
  ...puzzle,
  solved: true,
}))

export const sampleLanguageBreakdown = [
  { label: 'C++', count: 54, color: '#6f93ff' },
  { label: 'Python', count: 38, color: '#4ad08a' },
  { label: 'TypeScript', count: 24, color: '#e7b44c' },
  { label: 'Java', count: 16, color: '#f08a6c' },
  { label: 'JavaScript', count: 10, color: '#9c9b93' },
  { label: 'PHP', count: 6, color: '#5f5e58' },
]

export const sampleDifficultyBreakdown = [
  { label: 'Easy', count: 52, color: '#4ad08a' },
  { label: 'Medium', count: 68, color: '#e7b44c' },
  { label: 'Hard', count: 28, color: '#f08a6c' },
]

export const sampleMostSolvedTags = [
  { label: 'array', count: 44 },
  { label: 'hash-map', count: 36 },
  { label: 'dp', count: 29 },
  { label: 'graph', count: 24 },
  { label: 'binary-search', count: 19 },
  { label: 'two-pointers', count: 15 },
  { label: 'string', count: 14 },
  { label: 'tree', count: 13 },
  { label: 'sliding-window', count: 12 },
  { label: 'stack', count: 11 },
  { label: 'greedy', count: 10 },
  { label: 'bfs', count: 9 },
  { label: 'dfs', count: 9 },
  { label: 'sorting', count: 8 },
  { label: 'heap', count: 7 },
]

function makeBadgeImage(accent, glyph) {
  const svg = `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 96 96" fill="none"><rect width="96" height="96" rx="20" fill="#151514"/><rect x="4" y="4" width="88" height="88" rx="16" stroke="${accent}" stroke-opacity="0.45" stroke-width="2"/><circle cx="48" cy="48" r="24" fill="${accent}" fill-opacity="0.14" stroke="${accent}" stroke-width="2"/><text x="48" y="55" text-anchor="middle" fill="${accent}" font-family="monospace" font-size="20" font-weight="600">${glyph}</text></svg>`
  return `data:image/svg+xml;utf8,${encodeURIComponent(svg)}`
}

export const sampleProfileAchievements = [
  {
    id: 1,
    name: 'Top 5 Finisher',
    contest: 'fpt-algo-club · Weekly Round 18',
    date: 'Nov 16, 2026',
    image: makeBadgeImage('#6f93ff', '#4'),
  },
  {
    id: 2,
    name: 'First Blood Solver',
    contest: 'Graph Theory Sprint #6',
    date: 'Oct 04, 2026',
    image: makeBadgeImage('#4ad08a', '1ST'),
  },
  {
    id: 3,
    name: 'Zero-Bug Sweep',
    contest: 'Autumn Classic Qualifier',
    date: 'Aug 21, 2026',
    image: makeBadgeImage('#e7b44c', '100%'),
  },
]

export const sampleProfileSolvedPuzzles = samplePuzzles.map((puzzle) => ({
  ...puzzle,
  solved: true,
}))

export const sampleProfileContests = Array.from({ length: 12 }, (_, index) => {
  const num = 18 - index
  const status = index === 0 ? 'OPEN' : index === 1 ? 'UPCOMING' : 'CLOSED'
  const offsetHours = index === 0 ? 18 : index === 1 ? 42 : -index * 168
  const endTime = new Date(Date.now() + offsetHours * 3600 * 1000).toISOString()
  const startTime =
    index === 1
      ? new Date(Date.now() + 14 * 3600 * 1000).toISOString()
      : new Date(Date.now() - 4 * 3600 * 1000).toISOString()

  return {
    id: 200 + index,
    title: `Weekly Algorithm Round #${num}`,
    content: 'Timed competitive programming round covering graphs, DP, and data structures.',
    status,
    startTime,
    endTime,
    communityName: index % 2 === 0 ? 'fpt-algo-club' : 'ts-arena',
    registeredCount: 80 + index * 17,
    puzzleCount: 4 + (index % 3),
  }
})

export const sampleProfilePosts = Array.from({ length: 8 }, (_, index) => ({
  id: 900 + index,
  title: [
    'Notes on Dijkstra with Binary Heap vs Fibonacci Heap',
    'Clean TypeScript pattern for Segment Tree updates',
    'How I approached Weekly Round #18 Problem C',
    'Debugging Judge0 memory limits in C++ vectors',
    'Why sliding window beats prefix sums on variable windows',
    'PHP 8.3 array unpacking gotchas in puzzle wrappers',
    'Dynamic Programming state compression checklist',
    'Preparing for the Autumn Classic Qualifier',
  ][index],
  content:
    'Sharing a quick breakdown of time/space trade-offs, edge cases we hit during testing, and the cleanest implementation after refactoring.',
  createdAt: new Date(Date.now() - (index + 1) * 36 * 3600 * 1000).toISOString(),
  updatedAt: null,
  author: {
    userId: 1,
    name: 'Alex Thorne',
    imageUrl: '',
  },
  reaction: {
    upvotes: 14 + index * 3,
    downvotes: 0,
    userVote: 0,
    commentCount: 2 + (index % 5),
  },
  images: [],
  isPinned: false,
}))
