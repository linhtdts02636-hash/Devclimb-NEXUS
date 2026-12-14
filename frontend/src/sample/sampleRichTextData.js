// Dữ liệu mẫu cho Example.html: bài viết văn bản đa dạng thức (có codeblock) và bài viết giữ nguyên @Mention.

export const sampleRichPostHtml = `<h2>Optimizing Dijkstra with a Binary Heap</h2>
<p>Here is a clean <strong>C++</strong> template we use in <u>c/algorithms</u> for shortest-path puzzles. You can also check the <a href="https://cp-algorithms.com">reference notes</a>.</p>
<p style="text-align: center"><em>Always verify edge weights are non-negative before running Dijkstra.</em></p>
<ul>
  <li>Time complexity: <code>O((V + E) log V)</code></li>
  <li>Space complexity: <code>O(V + E)</code></li>
</ul>
<blockquote>Tip: initialize distances with <code>INF</code> large enough to avoid overflow on 64-bit sums.</blockquote>
<pre><code>vector&lt;long long&gt; dist(n, INF);
priority_queue&lt;pair&lt;long long, int&gt;, vector&lt;pair&lt;long long, int&gt;&gt;, greater&lt;&gt;&gt; pq;
dist[start] = 0;
pq.push({0, start});</code></pre>`

export const sampleRichPostMeta = {
  id: 501,
  title: 'Shortest Path Template & Code Block Preview',
  author: {
    userId: 7,
    name: 'Alex Thorne',
    imageUrl: '',
    role: { name: 'Maintainer', color: '#2554e8' },
  },
  createdAt: '2026-12-13T05:30:00Z',
  updatedAt: null,
  isPinned: false,
  reaction: { up: 18, down: 0, mine: null },
}

// Bài viết mẫu có @Mention để kiểm tra PostCard vẫn giữ nguyên hiển thị mention.
export const sampleMentionPost = {
  id: 502,
  title: 'Weekly Puzzle Review',
  content:
    'Hey @[Alex Thorne](u:7) and @[everyone](e:0), please review the new graph puzzle test cases before tonight.',
  author: {
    userId: 12,
    name: 'Linh Tran',
    imageUrl: '',
    role: { name: 'Mod', color: '#14804a' },
  },
  createdAt: '2026-12-13T04:15:00Z',
  updatedAt: null,
  isPinned: false,
  reaction: { up: 6, down: 0, mine: null },
}
