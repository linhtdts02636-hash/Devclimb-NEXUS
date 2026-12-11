// Dữ liệu mẫu hiển thị trên trang landing cho khách (không gọi API thật).
// Danh sách puzzle mẫu cho carousel ở mục Puzzle solving (#solve).
export const LANDING_PUZZLES = [
  {
    id: 1,
    title: 'Two Sum',
    content: 'Given an array of integers nums and an integer target, return indices of the two numbers such that they add up to target.',
    difficulty: 'Medium',
    languages: ['Python', 'Java', 'JS'],
    tags: ['Array', 'Hash Map'],
    authorName: 'minh.tran',
    createdLabel: '2 days ago',
    acceptance: '68%',
    community: { src: '/favicon.svg', name: 'fpt-algo-club', type: 'community' },
    proofAvatars: [
      { initials: 'MT', tone: 'a' },
      { initials: 'LC', tone: 'b' },
      { initials: 'HD', tone: 'c' },
    ],
    proofText: '142 solved',
  },
  {
    id: 2,
    title: 'Merge Intervals',
    content: 'Given an array of intervals where intervals[i] = [start_i, end_i], merge all overlapping intervals.',
    difficulty: 'Medium',
    languages: ['Python', 'C++', 'Java'],
    tags: ['Sorting', 'Intervals'],
    authorName: 'linh_cp',
    createdLabel: '5 days ago',
    acceptance: '54%',
    community: { src: '/favicon.svg', name: 'sd21304', type: 'community' },
    proofAvatars: [
      { initials: 'LC', tone: 'a' },
      { initials: 'KN', tone: 'b' },
    ],
    proofText: '89 solved',
  },
  {
    id: 3,
    title: 'Valid Parentheses',
    content: 'Given a string s containing just the characters (, ), {, }, [ and ], determine if the input string is valid.',
    difficulty: 'Easy',
    languages: ['Java', 'Python', 'PHP'],
    tags: ['Stack', 'String'],
    authorName: 'hung.dev',
    createdLabel: '1 week ago',
    acceptance: '79%',
    community: { src: '/favicon.svg', name: 'java-beginners', type: 'community' },
    proofAvatars: [
      { initials: 'HD', tone: 'a' },
      { initials: 'BM', tone: 'c' },
    ],
    proofText: '215 solved',
  },
  {
    id: 4,
    title: 'Word Ladder',
    content: 'Return the number of words in the shortest transformation sequence from beginWord to endWord.',
    difficulty: 'Hard',
    languages: ['C++', 'Python', 'TS'],
    tags: ['BFS', 'Graph'],
    authorName: 'khoa.nexus',
    createdLabel: '2 weeks ago',
    acceptance: '36%',
    community: { src: '/favicon.svg', name: 'fpt-algo-club', type: 'community' },
    proofAvatars: [
      { initials: 'KN', tone: 'b' },
    ],
    proofText: '31 solved',
  },
]

// Danh sách cuộc thi mẫu cho carousel trong mục Programming contests (#compete).
export const LANDING_CONTESTS = [
  {
    id: 1,
    title: 'Weekly Round 12',
    status: 'OPEN',
    countdownLabel: 'Ends in',
    countdown: '01:24:37',
    community: { src: '/favicon.svg', name: 'fpt-algo-club', type: 'community' },
    registeredLabel: 'Participants:',
    registeredCount: '86',
    puzzleCount: 4,
    actionLabel: 'View contest',
  },
  {
    id: 2,
    title: 'SD21304 Mid-term Lab',
    status: 'UPCOMING',
    countdownLabel: 'Starts in',
    countdown: '18:40:00',
    community: { src: '/favicon.svg', name: 'sd21304', type: 'community' },
    registeredLabel: 'Participants:',
    registeredCount: '38',
    puzzleCount: 3,
    actionLabel: 'Register Now',
  },
  {
    id: 3,
    title: 'Java Warmup #5',
    status: 'CLOSED',
    countdownLabel: 'Ended',
    countdown: '2d ago',
    community: { src: '/favicon.svg', name: 'java-beginners', type: 'community' },
    registeredLabel: 'Participants:',
    registeredCount: '124',
    puzzleCount: 5,
    actionLabel: 'View Results',
  },
]

// Danh sách bài viết mẫu cho carousel ở mục Community discussions (#posts).
export const LANDING_POSTS = [
{
  id: 101,
  content: 'Took me a while to notice the [3, 3] case lol. Almost submitted the wrong thing.',
  createdAt: new Date(Date.now() - 2 * 60 * 60 * 1000).toISOString(),
  author: {
    userId: 1,
    name: 'minh.tran',
    imageUrl: '',
    role: { name: 'Moderator', color: '#2554e8' },
  },
  reaction: { upvotes: 24, downvotes: 1, myReaction: null },
},
{
  id: 102,
  content: 'spent way too long debugging because I used < instead of <= 💔 🥀',
  createdAt: new Date(Date.now() - 5 * 60 * 60 * 1000).toISOString(),
  author: {
    userId: 2,
    name: 'linh_cp',
    imageUrl: '',
    role: { name: 'Teaching assistant', color: '#14804a' },
  },
  reaction: { upvotes: 18, downvotes: 0, myReaction: null },
},
  {
    id: 103,
    title: "I've put together a collection of Java practice resources.",
    content: 'Covers HashMap patterns, array traversal, and common pitfalls with Scanner vs BufferedReader for timed puzzles.',
    createdAt: new Date(Date.now() - 24 * 60 * 60 * 1000).toISOString(),
    author: {
      userId: 3,
      name: 'hung.dev',
      imageUrl: '',
      role: { name: 'Puzzle setter', color: '#9a6a00' },
    },
    reaction: { upvotes: 31, downvotes: 0, myReaction: null },
  },
  {
    id: 104,
    title: 'Tips for optimizing DP state transitions in C++ and Java',
    content: 'Rolling arrays cut memory usage in half on knapsack-style puzzles and keep cache locality high.',
    createdAt: new Date(Date.now() - 2 * 24 * 60 * 60 * 1000).toISOString(),
    author: {
      userId: 4,
      name: 'khoa.nexus',
      imageUrl: '',
      role: { name: 'Moderator', color: '#2554e8' },
    },
    reaction: { upvotes: 29, downvotes: 2, myReaction: null },
  },
  {
    id: 105,
    title: 'Weekly Round 12 post-contest editorial & hints',
    content: 'Shared our breakdown for puzzles A through D, including edge cases for empty intervals and negative weights.',
    createdAt: new Date(Date.now() - 3 * 24 * 60 * 60 * 1000).toISOString(),
    author: {
      userId: 5,
      name: 'byte_me',
      imageUrl: '',
      role: { name: 'Member', color: '#66665f' },
    },
    reaction: { upvotes: 42, downvotes: 0, myReaction: null },
  },
]

// Dữ liệu mẫu cho trình chạy thử test ẩn ở mục Solve (#solve), khớp hàm twoSum(nums, target).
export const LANDING_TEST_CASES = [
  '([2,7,11,15], 9) → [0,1]',
  '([3,2,4], 6) → [1,2]',
  '([3,3], 6) → [0,1]',
  '([-1,-2,-3,-4,-5], -8) → [2,4]',
  '([2,7,11,15], 9) → [0,1]',
]

export const LANDING_LANGUAGE_MS = {
  python: 12,
  javascript: 14,
  java: 9,
  typescript: 15,
  cpp: 4,
  php: 18,
}

// Dữ liệu mẫu cho luồng kết quả Judge0 ở mục Judge (#judge).
export const LANDING_SUBMISSIONS = [
  ['two-sum', 'ACCEPTED', '12 ms'],
  ['valid-parentheses', 'WRONG ANSWER', '8 ms'],
  ['merge-intervals', 'ACCEPTED', '31 ms'],
  ['lru-cache', 'TIME LIMIT', '2000 ms'],
  ['binary-search', 'ACCEPTED', '6 ms'],
  ['coin-change', 'ACCEPTED', '52 ms'],
  ['word-ladder', 'RUNTIME ERROR', '–'],
  ['top-k-frequent', 'ACCEPTED', '19 ms'],
]

// Dữ liệu mẫu cho bảng xếp hạng cuộc thi ở mục Compete (#compete).
export const LANDING_LEADERBOARD = [
  ['minh.tran', 512],
  ['linh_cp', 498],
  ['hung.dev', 471],
  ['khoa.nexus', 455],
  ['byte_me', 430],
  ['sigma.loop', 402],
]

// Dữ liệu mẫu cho 3 cộng đồng minh hoạ ở mục Communities (#communities), bám sát thông tin trên CommunityPage.
export const LANDING_COMMUNITIES = [
  {
    n: 'FPT Algo Club',
    u: 'devclimb.app/community/fpt-algo-club',
    vis: 'public',
    members: '142 members',
    d: 'A community for students interested in practicing algorithms and participating in weekly contests.',
    roles: [['Owner', 1], ['Moderators', 3], ['Puzzle setters', 6], ['Members', 142]],
    rows: [
      ['Created', 'Jan 2025'],
      ['Moderators', 'minh.tran, linh_cp, khoa.nexus'],
      ['Top solver', 'minh.tran · 42 solves'],
      ['Community tags', 'Algorithms, Graph, DP'],
    ],
  },
  {
    n: 'SD21304 class',
    u: 'devclimb.app/community/sd21304',
    vis: 'private',
    members: '38 members',
    d: 'A private class community for programming assignments and timed assessments.',
    roles: [['Owner', 1], ['Teaching assistants', 2], ['Members', 38]],
    rows: [
      ['Created', 'Feb 2026'],
      ['Moderators', 'thay.nam, linh_cp'],
      ['Top solver', 'linh_cp · 18 solves'],
      ['Community tags', 'Lab, Sorting, Recursion'],
    ],
  },
  {
    n: 'Java Beginners',
    u: 'devclimb.app/community/java-beginners',
    vis: 'open',
    members: '310 members',
    d: 'A community focused on introductory programming puzzles using Java.',
    roles: [['Owner', 1], ['Moderators', 2], ['Puzzle setters', 4], ['Members', 310]],
    rows: [
      ['Created', 'Sep 2025'],
      ['Moderators', 'hung.dev, byte_me'],
      ['Top solver', 'hung.dev · 35 solves'],
      ['Community tags', 'Java, Arrays, Strings'],
    ],
  },
]
