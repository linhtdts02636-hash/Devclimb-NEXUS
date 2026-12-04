// Dữ liệu mẫu cho trang Home Feed (chỉ dùng để minh họa giao diện frontend).
// Mọi nội dung giả lập đều phải giữ nguyên nhãn "sample data for illustration" theo DOCS/DESIGN.md.

export const DIFFICULTY_LABELS = {
  easy: 'Easy',
  med: 'Medium',
  hard: 'Hard',
}

export const FEED_TABS = [
  { key: 'all', label: 'For you' },
  { key: 'puzzle', label: 'Puzzles' },
  { key: 'post', label: 'Posts' },
  { key: 'contest', label: 'Contests' },
  { key: 'people', label: 'People' },
]

export const ONBOARDING_LANGUAGES = [
  { id: 'py', label: 'Python' },
  { id: 'js', label: 'JavaScript' },
  { id: 'java', label: 'Java' },
  { id: 'cs', label: 'C#' },
  { id: 'php', label: 'PHP' },
]

export const ONBOARDING_LEVELS = [
  { id: 'beginner', label: 'Just starting' },
  { id: 'some', label: 'Some experience' },
  { id: 'confident', label: 'Confident' },
]

export const SAMPLE_ANNOUNCEMENT = {
  id: 'ann-dotnet-8',
  title: 'Platform update:',
  body: 'C# submissions now run on .NET 8. Maintenance window Sun 02:00–03:00.',
}

export const SAMPLE_CONTINUE_PUZZLE = {
  id: 1,
  title: 'Two Sum',
  diff: 'med',
  passedTests: 11,
  totalTests: 12,
  statusText: 'best: 11 / 12 · time limit on test 12',
  to: '/puzzle/1',
}

export const SAMPLE_MY_COMMUNITIES = [
  { name: 'fpt-algo-club', abbr: 'FA', unread: 4 },
  { name: 'sd21304', abbr: 'SD', unread: 1 },
  { name: 'night-owls-cp', abbr: 'NO', unread: 0 },
]

// Chuỗi 28 ngày gần nhất (0..3 tương ứng mức độ hoạt động trong ngày).
export const SAMPLE_STREAK_LEVELS = '3021320132203312012333221133'.split('').map(Number)

export const SAMPLE_STREAK_STATS = {
  solvedDays: 25,
  windowDays: 28,
  currentStreak: 14,
  bestStreak: 21,
}

export const SAMPLE_UPCOMING_CONTESTS = [
  { id: 1, title: 'Weekly round 13', status: 'UPCOMING', countdown: 'Sat 20:00 · 90m' },
  { id: 2, title: 'SD21304 mid-term', status: 'OPEN', countdown: 'Fri 19:00 · 60m' },
]

export const SAMPLE_TRENDING_PUZZLE_TAGS = [
  { label: 'arrays', count: 142 },
  { label: 'hash-map', count: 118 },
  { label: 'two-pointers', count: 96 },
  { label: 'graphs', count: 84 },
  { label: 'dp', count: 73 },
  { label: 'binary-search', count: 61 },
]

export const SAMPLE_TRENDING_POST_TAGS = [
  { label: 'java', count: 89 },
  { label: 'interview-prep', count: 74 },
  { label: 'python', count: 68 },
  { label: 'complexity', count: 52 },
  { label: 'contest-editorial', count: 47 },
  { label: 'spring-boot', count: 39 },
]

export const SAMPLE_COMMUNITY_RANK = {
  community: 'fpt-algo-club',
  entries: [
    { rank: '01', name: 'minh.tran', points: 512, isMe: false },
    { rank: '02', name: 'linh_cp', points: 498, isMe: false },
    { rank: '03', name: 'hung.dev', points: 471, isMe: false },
    { rank: '04', name: 'khoa.nexus (you)', points: 455, isMe: true },
  ],
}

export const SAMPLE_SUGGESTED_COMMUNITIES = [
  { abbr: 'JB', name: 'java-beginners', meta: '310 members · Java' },
  { abbr: 'GR', name: 'graph-theory-vn', meta: '88 members · weekly' },
  { abbr: 'IC', name: 'interview-club', meta: '204 members' },
]

export const SAMPLE_NEXT_ACHIEVEMENT = {
  title: 'Hash map hunter',
  progressLabel: '7 / 10 hash map puzzles',
  current: 7,
  target: 10,
}

// Tạo danh sách mục feed mẫu dựa trên mốc thời gian hiện tại để đồng hồ đếm ngược cuộc thi luôn hợp lệ.
export function createSampleFeedPool(nowMs = Date.now()) {
  return [
    {
      id: 'p1',
      puzzleId: 1,
      type: 'puzzle',
      title: 'Longest Consecutive Sequence',
      diff: 'med',
      tags: ['hash set', 'array'],
      acc: '38%',
      reason: 'You solved 3 hash map puzzles this week',
      friends: ['LC', 'MT', 'HD'],
      fcount: 5,
      score: [
        ['topic match', 0.41],
        ['community', 0.22],
        ['difficulty fit', 0.18],
        ['freshness', 0.06],
      ],
    },
    {
      id: 'c1',
      contestId: 1,
      type: 'contest',
      title: 'Weekly round 13',
      comm: 'fpt-algo-club',
      starts: nowMs + (2 * 86400 + 5 * 3600 + 12 * 60) * 1000,
      dur: '90 min',
      puzzlesCount: 4,
      reg: 38,
      reason: 'Your community, and you joined round 12',
      score: [
        ['community', 0.48],
        ['habit', 0.3],
        ['timing', 0.12],
      ],
      cold: {
        rank: 4,
        reason: 'Open to everyone and starts soon',
        score: [
          ['popularity', 0.45],
          ['timing', 0.3],
          ['open to all', 0.2],
        ],
      },
    },
    {
      id: 'c2',
      contestId: 2,
      type: 'contest',
      title: 'SD21304 mid-term',
      comm: 'sd21304',
      starts: nowMs + (1 * 86400 + 3 * 3600 + 40 * 60) * 1000,
      dur: '60 min',
      puzzlesCount: 3,
      reg: 52,
      reason: 'Your class community',
      score: [
        ['community', 0.5],
        ['urgency', 0.3],
        ['timing', 0.14],
      ],
    },
    {
      id: 'c3',
      contestId: 3,
      type: 'contest',
      title: 'Night Owls sprint',
      comm: 'night-owls-cp',
      starts: nowMs + (5 * 86400 + 2 * 3600) * 1000,
      dur: '45 min',
      puzzlesCount: 2,
      reg: 24,
      reason: 'Popular with night-owls-cp members',
      score: [
        ['community', 0.42],
        ['popularity', 0.26],
        ['timing', 0.18],
      ],
    },
    {
      id: 's1',
      type: 'post',
      comm: 'fpt-algo-club',
      chan: '#editorials',
      author: 'hung.dev',
      ago: '3 h',
      title: 'Round 12 editorial: why C was harder than it looked',
      body: 'Word Ladder needs BFS over the dictionary, not over the alphabet. Bucketing neighbours by wildcard pattern cuts it from O(n²·L) to O(n·L²).',
      codeTokens: [
        [{ text: '# bucket words by wildcard pattern', kind: 'c' }],
        [
          { text: 'for', kind: 'k' },
          { text: ' w ', kind: '' },
          { text: 'in', kind: 'k' },
          { text: ' words:', kind: '' },
        ],
        [
          { text: '    ', kind: '' },
          { text: 'for', kind: 'k' },
          { text: ' i ', kind: '' },
          { text: 'in', kind: 'k' },
          { text: ' range(len(w)):', kind: '' },
        ],
        [
          { text: '        buckets[w[:i] + ', kind: '' },
          { text: '"*"', kind: 'k' },
          { text: ' + w[i+1:]].append(w)', kind: '' },
        ],
      ],
      tags: ['editorial', 'BFS'],
      likes: 42,
      comments: 9,
      reason: 'From a community you joined',
      score: [
        ['community', 0.52],
        ['engagement', 0.24],
        ['freshness', 0.15],
      ],
    },
    {
      id: 'u1',
      type: 'people',
      reason: 'They solve the same topics as you',
      people: [
        { initials: 'LC', handle: 'linh_cp', meta: '498 pts · 12 shared' },
        { initials: 'BM', handle: 'byte_me', meta: '430 pts · 9 shared' },
        { initials: 'SL', handle: 'sigma.loop', meta: '402 pts · 7 shared' },
      ],
      score: [
        ['topic overlap', 0.46],
        ['same community', 0.31],
        ['activity', 0.11],
      ],
    },
    {
      id: 'p2',
      puzzleId: 2,
      type: 'puzzle',
      title: 'Subarray Sum Equals K',
      diff: 'med',
      tags: ['prefix sum', 'hash map'],
      acc: '44%',
      reason: 'Next step after Two Sum',
      friends: ['BM', 'KN'],
      fcount: 2,
      score: [
        ['topic match', 0.38],
        ['difficulty fit', 0.27],
        ['follow-up of', 0.21],
        ['freshness', 0.04],
      ],
    },
    {
      id: 's2',
      type: 'post',
      comm: 'night-owls-cp',
      chan: '#general',
      author: 'sigma.loop',
      ago: '7 h',
      title: 'I went from TLE to 31 ms on Merge Intervals. Here is what changed.',
      body: 'Sorting once and merging in place instead of rebuilding the list on every overlap. A small change, 40× faster on the big test.',
      tags: ['performance'],
      likes: 27,
      comments: 6,
      reason: 'Popular in a community you joined',
      score: [
        ['engagement', 0.44],
        ['community', 0.3],
        ['topic match', 0.12],
      ],
    },
    {
      id: 'p3',
      puzzleId: 3,
      type: 'puzzle',
      title: 'LRU Cache',
      diff: 'hard',
      tags: ['design', 'linked list'],
      acc: '29%',
      reason: 'Popular in fpt-algo-club this week',
      friends: ['MT'],
      fcount: 11,
      score: [
        ['community trend', 0.39],
        ['topic match', 0.2],
        ['difficulty stretch', 0.17],
      ],
    },
    {
      id: 's3',
      type: 'post',
      comm: 'sd21304',
      chan: '#announcements',
      author: 'teacher.binh',
      ago: '1 d',
      title: 'Mid-term contest: rules and allowed languages',
      body: 'Friday 19:00, 60 minutes, 3 puzzles. Any of the five languages. Discussion threads stay locked during the contest.',
      tags: ['pinned'],
      likes: 15,
      comments: 2,
      reason: 'From your class community',
      score: [
        ['community', 0.6],
        ['importance', 0.25],
      ],
    },
    {
      id: 'p4',
      puzzleId: 2,
      type: 'puzzle',
      title: 'Valid Parentheses',
      diff: 'easy',
      tags: ['stack'],
      acc: '61%',
      reason: 'A quick win to keep your streak',
      friends: [],
      fcount: 0,
      score: [
        ['streak keeper', 0.42],
        ['difficulty fit', 0.3],
        ['topic gap', 0.14],
      ],
      cold: {
        rank: 1,
        reason: 'Easy, and popular with new members',
        friends: [],
        fcount: 0,
        score: [
          ['popularity', 0.5],
          ['beginner friendly', 0.3],
          ['short to solve', 0.2],
        ],
      },
    },
    {
      id: 'p5',
      puzzleId: 4,
      type: 'puzzle',
      only: 'new',
      title: 'Reverse a String',
      diff: 'easy',
      tags: ['string', 'two pointers'],
      acc: '78%',
      reason: 'Easy, and popular with new members',
      friends: [],
      fcount: 0,
      score: [
        ['popularity', 0.46],
        ['beginner friendly', 0.34],
        ['short to solve', 0.2],
      ],
      cold: {
        rank: 2,
      },
    },
    {
      id: 's4',
      type: 'post',
      only: 'new',
      comm: 'fpt-algo-club',
      chan: '#welcome',
      author: 'hung.dev',
      ago: '2 d',
      title: 'New here? Start with these five puzzles',
      body: 'Two Sum, Valid Parentheses, Reverse a String, Binary Search and Fizz Buzz. Do them in any order, and ask in the comments if one is stuck.',
      tags: ['pinned', 'beginners'],
      likes: 61,
      comments: 14,
      reason: 'Pinned in a popular community',
      score: [
        ['popularity', 0.5],
        ['pinned', 0.3],
        ['beginner friendly', 0.2],
      ],
      cold: {
        rank: 3,
      },
    },
  ]
}
