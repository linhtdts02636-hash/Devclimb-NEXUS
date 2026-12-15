<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { gsap } from 'gsap'
import Avatar from '../../components/common/Avatar.vue'
import PostCard from '../../components/common/PostCard.vue'
import GuestNavbar from '../../components/layouts/guest/GuestNavbar.vue'
import SiteFooter from '../../components/layouts/SiteFooter.vue'
import UserNavbar from '../../components/layouts/user/UserNavbar.vue'
import ContestCard from '../../features/contest/components/ContestCard.vue'
import { EDITOR_LANGUAGES } from '../../features/editor/codeEditor'
import PuzzleCard from '../../features/puzzle/components/PuzzleCard.vue'
import { LANDING_CONTESTS, LANDING_POSTS, LANDING_PUZZLES } from '../../sample/sampleLandingData'
import { useAuthStore } from '../../stores/authStore'
import { mountLandingAnimations } from './landingAnimations'

const authStore = useAuthStore()
const isSignedIn = computed(() => authStore.status === 'authenticated')

// Tách 2 bài thảo luận puzzle đầu tiên cho mục Puzzle discussions; các bài còn lại chạy trong carousel #posts.
const discussionPosts = LANDING_POSTS.slice(0, 2)
const carouselPosts = LANDING_POSTS.slice(2)
const puzzleTrackItems = [...LANDING_PUZZLES, ...LANDING_PUZZLES.slice(0, 2)]
const contestTrackItems = [...LANDING_CONTESTS, ...LANDING_CONTESTS.slice(0, 2)]
const postTrackItems = [...carouselPosts, ...carouselPosts.slice(0, 2)]

const LANGUAGE_SHORT = {
  python: 'py',
  javascript: 'js',
  java: 'jv',
  typescript: 'ts',
  cpp: 'c++',
  php: 'php',
}

const puzzlePaused = ref(false)
const contestPaused = ref(false)
const postsPaused = ref(false)

const puzzleTrackRef = ref(null)
const contestTrackRef = ref(null)
const postTrackRef = ref(null)

let puzzleIndex = 0
let contestIndex = 0
let postIndex = 0
let unmountLandingAnimations = null
let carouselTimer = null

const prefersReducedMotion = () =>
  typeof window !== 'undefined' && Boolean(window.matchMedia?.('(prefers-reduced-motion: reduce)')?.matches)

// Trượt track ngang từng thẻ một bằng GSAP; khi hết vòng thì đặt lại xPercent về 0.
function advanceTrack(trackEl, currentIndex, itemCount, trackLength, setIndex) {
  if (!trackEl) return
  const nextIndex = currentIndex + 1
  setIndex(nextIndex)
  gsap.to(trackEl, {
    xPercent: -(nextIndex * 100) / trackLength,
    duration: 0.55,
    ease: 'power2.inOut',
    overwrite: true,
    onComplete: () => {
      if (nextIndex >= itemCount) {
        setIndex(0)
        gsap.set(trackEl, { xPercent: 0 })
      }
    },
  })
}

onMounted(() => {
  authStore.initialize()
  unmountLandingAnimations = mountLandingAnimations()
  if (!prefersReducedMotion()) {
    carouselTimer = window.setInterval(() => {
      if (!puzzlePaused.value) {
        advanceTrack(puzzleTrackRef.value, puzzleIndex, LANDING_PUZZLES.length, puzzleTrackItems.length, (i) => {
          puzzleIndex = i
        })
      }
      if (!contestPaused.value) {
        advanceTrack(contestTrackRef.value, contestIndex, LANDING_CONTESTS.length, contestTrackItems.length, (i) => {
          contestIndex = i
        })
      }
      if (!postsPaused.value) {
        advanceTrack(postTrackRef.value, postIndex, carouselPosts.length, postTrackItems.length, (i) => {
          postIndex = i
        })
      }
    }, 3500)
  }
})

onBeforeUnmount(() => {
  unmountLandingAnimations?.()
  if (carouselTimer) window.clearInterval(carouselTimer)
})
</script>

<template>
<div class="landing-page">
<RouterLink class="announce" to="/explore/communities">DevClimb Nexus is now in beta. Explore community-managed puzzle libraries, programming contests, and more.</RouterLink>
<UserNavbar v-if="isSignedIn" />
<GuestNavbar v-else />

<main class="frame">
<!-- =================== PHẦN HERO =================== -->
<header class="hero" id="hero">
  <div class="cells" id="cells" aria-hidden="true"></div>
  <span class="corner-l" id="cl1">[ 200 OK ]</span><span class="corner-l" id="cl2">[ ACCEPTED ]</span>
  <span class="corner-l" id="cl3">[ .PY ]</span><span class="corner-l" id="cl4">[ .JAVA ]</span>
  <div class="hero-in" id="heroIn">
    <pre class="ascii l" id="asL" aria-hidden="true"></pre><pre class="ascii r" id="asR" aria-hidden="true"></pre>
    <h1 id="h1">
      <span class="l1">A programming platform</span>
      <span class="l2">built around communities.</span>
    </h1>
    <p class="sub">Solve programming puzzles, participate in contests, and contribute to shared puzzle libraries. Each community manages its own puzzles, members, and activities.</p>
    <div class="cta-row"><RouterLink class="btn p" to="/login">Get started</RouterLink><RouterLink class="btn" to="/explore/communities">Explore communities</RouterLink></div>
  </div>
</header>

<!-- =================== 01 · GIẢI BÀI =================== -->
<section class="sec flush" id="solve"><span class="plus l" aria-hidden="true">+</span><span class="plus r" aria-hidden="true">+</span>
  <div class="sh">
    <div><div class="label"><b>[ 01 / 06 ]</b> solve</div><h2 class="rv">Puzzle <span class="ac">solving</span></h2></div>
    <div class="r rv"><p class="lead">Browse programming puzzles, write solutions in your preferred language, and submit them for automated evaluation. Each puzzle includes its description, constraints, and test cases.</p></div>
  </div>
  <div class="bleed" data-ui>
    <div class="pstrip"><h3>Two Sum</h3><span class="badge">Medium</span><p>Return the indices of the two numbers in <code>nums</code> that add up to <code>target</code>.</p></div>
    <div class="pg-body">
      <div class="rail" role="tablist" aria-label="Language" id="ptabs">
        <button
          v-for="(lang, idx) in EDITOR_LANGUAGES"
          :key="lang.id"
          class="ptab"
          role="tab"
          :aria-selected="idx === 0 ? 'true' : 'false'"
          :data-l="lang.id"
        >
          <i class="lg">{{ LANGUAGE_SHORT[lang.id] || lang.id }}</i>{{ lang.label }}
        </button>
      </div>
      <div class="pane src" id="src"></div>
      <div class="pane out"><div class="ohead"><span>Hidden tests</span><button class="btn p sm" id="runBtn">Run again</button></div><div class="tl" id="judgeT" aria-live="polite"></div><div class="vline" id="vline"></div></div>
    </div>
  </div>
  <div
    class="puzzle-carousel carousel-viewport"
    aria-roledescription="carousel"
    aria-label="Featured puzzles"
    @mouseenter="puzzlePaused = true"
    @mouseleave="puzzlePaused = false"
    @focusin="puzzlePaused = true"
    @focusout="puzzlePaused = false"
  >
    <div
      ref="puzzleTrackRef"
      class="carousel-track"
      :style="{ width: `${(puzzleTrackItems.length / 2) * 100}%` }"
    >
      <div
        v-for="(puzzle, idx) in puzzleTrackItems"
        :key="`p-${idx}-${puzzle.id}`"
        class="carousel-item"
        :style="{ flex: `0 0 ${100 / puzzleTrackItems.length}%` }"
        @click.capture.prevent.stop
      >
        <PuzzleCard v-bind="puzzle" />
      </div>
    </div>
  </div>
</section>

<!-- =================== 02 · CHẤM BÀI =================== -->
<section class="sec flush" id="judge"><span class="plus l" aria-hidden="true">+</span><span class="plus r" aria-hidden="true">+</span>
  <div class="sh">
    <div><div class="label"><b>[ 02 / 06 ]</b> judge</div><h2 class="rv">Submission <span class="ac">evaluation</span></h2></div>
    <div class="r rv"><p class="lead">All submissions are evaluated through Judge0 against predefined test cases. Execution time and memory limits are applied consistently across practice sessions and contests.</p></div>
  </div>
  <div class="bleed jband">
    <div class="diag" id="diag">
      <div class="flow-wrap">
        <svg class="arch-loop" viewBox="0 0 420 56" aria-hidden="true">
          <path d="M 364 52 Q 210 2 56 52" />
          <circle class="arch-dot" cx="364" cy="52" r="4" />
        </svg>
        <div class="flow">
          <div class="node"><div class="box"><svg class="arc2" viewBox="0 0 92 92"><circle cx="46" cy="46" r="44" stroke-dasharray="60 220"/></svg><svg class="arc" viewBox="0 0 76 76"><circle cx="38" cy="38" r="36" stroke-dasharray="70 160"/></svg><span class="glyph">&lt;/&gt;</span></div><span class="cap">YOUR CODE</span></div>
          <div class="wire"><i></i></div>
          <div class="node mid"><div class="box"><svg class="arc2" viewBox="0 0 92 92"><circle cx="46" cy="46" r="44" stroke-dasharray="60 220"/></svg><svg class="arc" viewBox="0 0 76 76"><circle cx="38" cy="38" r="36" stroke-dasharray="70 160"/></svg><span class="glyph">J0</span></div><span class="cap">JUDGE0</span></div>
          <div class="wire"><i></i></div>
          <div class="node"><div class="box"><svg class="arc2" viewBox="0 0 92 92"><circle cx="46" cy="46" r="44" stroke-dasharray="60 220"/></svg><svg class="arc" viewBox="0 0 76 76"><circle cx="38" cy="38" r="36" stroke-dasharray="70 160"/></svg><span class="glyph">SYS</span></div><span class="cap">SYSTEM</span></div>
        </div>
      </div>
    </div>
    <div class="feed"><div class="hd"><span>puzzle</span><span>verdict</span><span>time</span></div><div class="rows"><div id="subrows"></div></div></div>
  </div>
</section>

<!-- =================== 03 · THI ĐẤU & THẢO LUẬN =================== -->
<section class="sec" id="compete"><span class="plus l" aria-hidden="true">+</span><span class="plus r" aria-hidden="true">+</span>
  <div class="sh">
    <div><div class="label"><b>[ 03 / 06 ]</b> compete</div><h2 class="rv">Programming <span class="ac">contests</span></h2></div>
    <div class="r rv"><p class="lead">Communities can organize timed contests with selected puzzles and a live leaderboard. Participants can track their results and discuss puzzles after solving them.</p></div>
  </div>
  <div class="bento">
    <article class="card rv"><h3>Contest leaderboard</h3><p>Rankings update as accepted submissions are recorded. Leaderboards are available for individual contests and across entire communities.</p><div class="viz"><div class="cap2">fpt-algo-club · weekly round 12</div><div class="lb" id="lb"></div></div></article>
    <article class="card rv">
      <h3>Puzzle discussions</h3>
      <p>Each puzzle has a discussion thread that becomes accessible after a participant passes all test cases.</p>
      <div class="discussion-posts" @click.capture.prevent.stop>
        <PostCard v-for="post in discussionPosts" :key="`disc-${post.id}`" :post="post" />
      </div>
    </article>
    <div
      class="contest-carousel carousel-viewport rv"
      aria-roledescription="carousel"
      aria-label="Featured contests"
      @mouseenter="contestPaused = true"
      @mouseleave="contestPaused = false"
      @focusin="contestPaused = true"
      @focusout="contestPaused = false"
    >
      <div
        ref="contestTrackRef"
        class="carousel-track"
        :style="{ width: `${(contestTrackItems.length / 2) * 100}%` }"
      >
        <div
          v-for="(contest, idx) in contestTrackItems"
          :key="`c-${idx}-${contest.id}`"
          class="carousel-item"
          :style="{ flex: `0 0 ${100 / contestTrackItems.length}%` }"
        >
          <ContestCard v-bind="contest" />
        </div>
      </div>
    </div>
  </div>
</section>

<!-- =================== 04 · CỘNG ĐỒNG =================== -->
<section class="sec flush" id="communities"><span class="plus l" aria-hidden="true">+</span><span class="plus r" aria-hidden="true">+</span>
  <div class="sh">
    <div><div class="label"><b>[ 04 / 06 ]</b> communities</div><h2 class="rv">Community <span class="ac">management</span></h2></div>
    <div class="r rv"><p class="lead">Each community has its own members, configurable roles, puzzle library, and contests. Members can contribute puzzles, while moderators review submissions before they become part of the library.</p><RouterLink class="link" to="/explore/communities">Browse communities ›</RouterLink></div>
  </div>
  <div class="bleed cm" aria-live="polite">
    <div class="cm-id">
      <div class="cm-banner" aria-hidden="true">
        <svg viewBox="0 0 1200 176" preserveAspectRatio="none">
          <path d="M0 176V124l160-52 140 42 180-72 200 84 150-42 190 62 180-32v62z" fill="var(--s3)" opacity=".55" />
          <path d="M0 176V146l200-42 160 32 220-62 180 72 170-32 270 52v10z" fill="var(--ac)" opacity=".16" />
        </svg>
      </div>
      <header class="cm-header">
        <Avatar class="cm-avatar-box" name="DevClimb Community" type="community" :size="72" :show-name="false" :clickable="false" />
        <div class="cm-identity">
          <span class="url" id="cmUrl"></span>
          <h3 id="cmName"></h3>
        </div>
      </header>
      <p id="cmDesc"></p>
      <div class="roles" id="cmRoles"></div>
    </div>
    <div class="cm-rows" id="cmRows"></div>
  </div>
</section>

<!-- =================== 05 · BÀI VIẾT CỘNG ĐỒNG =================== -->
<section class="sec" id="posts"><span class="plus l" aria-hidden="true">+</span><span class="plus r" aria-hidden="true">+</span>
  <div class="sh">
    <div><div class="label"><b>[ 05 / 06 ]</b> posts</div><h2 class="rv">Community <span class="ac">discussions</span></h2></div>
    <div class="r rv"><p class="lead">Keep up with what's happening in your communities. Share programming questions, discuss different approaches to a puzzle, or post updates for other members.</p></div>
  </div>
  <div
    class="posts-carousel carousel-viewport"
    aria-roledescription="carousel"
    aria-label="Community posts"
    @mouseenter="postsPaused = true"
    @mouseleave="postsPaused = false"
    @focusin="postsPaused = true"
    @focusout="postsPaused = false"
  >
    <div
      ref="postTrackRef"
      class="carousel-track"
      :style="{ width: `${(postTrackItems.length / 2) * 100}%` }"
    >
      <div
        v-for="(post, idx) in postTrackItems"
        :key="`post-${idx}-${post.id}`"
        class="carousel-item"
        :style="{ flex: `0 0 ${100 / postTrackItems.length}%` }"
        @click.capture.prevent.stop
      >
        <PostCard :post="post" />
      </div>
    </div>
  </div>
</section>

<!-- =================== 06 · CÂU HỎI THƯỜNG GẶP =================== -->
<section class="sec" id="faq"><span class="plus l" aria-hidden="true">+</span><span class="plus r" aria-hidden="true">+</span>
  <div class="faq">
    <div class="stick"><div class="label"><b>[ 06 / 06 ]</b> faq</div><h2 class="rv">Frequently asked <span class="ac">questions</span></h2></div>
    <div class="rv">
      <div class="qa open"><button aria-expanded="true">Which programming languages are supported?<i>+</i></button><div class="a"><div><p>You can submit solutions in Python, Java, JavaScript, TypeScript, C++, and PHP.</p></div></div></div>
      <div class="qa">
        <button aria-expanded="false">How are submissions evaluated?<i>+</i></button>
        <div class="a"><div><p>Submissions are executed through Judge0 and checked against the puzzle's test cases. Each submission receives a verdict based on its result, execution time, and memory usage.</p></div></div>
      </div>
      <div class="qa">
        <button aria-expanded="false">Do failed submissions count as solved puzzles?<i>+</i></button>
        <div class="a"><div><p>No. Every attempt is recorded in your submission history, but a puzzle is only marked as solved after all test cases pass.</p></div></div>
      </div>
      <div class="qa">
        <button aria-expanded="false">How do community roles work?<i>+</i></button>
        <div class="a"><div><p>Community owners can manage membership and assign roles. Moderators help manage community activities and review puzzle contributions. Additional permissions depend on the community's role configuration.</p></div></div>
      </div>
      <div class="qa">
        <button aria-expanded="false">Can I participate in programming contests?<i>+</i></button>
        <div class="a"><div><p>Yes. Communities can organize timed contests with selected puzzles. You can submit solutions during the contest and follow the leaderboard as results are updated.</p></div></div>
      </div>
      <div class="qa">
        <button aria-expanded="false">When can I access a puzzle's discussion?<i>+</i></button>
        <div class="a"><div><p>The discussion thread becomes available after you submit a solution that passes all test cases. This keeps solutions and hints hidden while you're still working on the puzzle.</p></div></div>
      </div>
      <div class="qa">
        <button aria-expanded="false">Are all communities public?<i>+</i></button>
        <div class="a"><div><p>No. Communities can be public, open, or private. Access and membership depend on the community's configuration.</p></div></div>
      </div>
      <div class="qa">
        <button aria-expanded="false">Can I publish posts in a community?<i>+</i></button>
        <div class="a"><div><p>Yes. Members can publish posts to their community's timeline to ask questions, share resources, discuss programming topics, and provide updates.</p></div></div>
      </div>
      <div class="qa">
        <button aria-expanded="false">How do I sign in?<i>+</i></button>
        <div class="a"><div><p>You can create an account using email and password, or sign in with Google or GitHub.</p></div></div>
      </div>
    </div>
  </div>
</section>

<!-- =================== BẮT ĐẦU =================== -->
<section class="sec ready" id="ready"><span class="plus l" aria-hidden="true">+</span><span class="plus r" aria-hidden="true">+</span>
  <div>
    <h2 class="rv">Get started with <span class="ac">DevClimb Nexus</span></h2>
    <p class="rv">Create an account, join a community, and start solving puzzles from its library.</p>
    <div class="cta-row rv"><RouterLink class="btn p" to="/login">Create account</RouterLink><RouterLink class="btn" to="/explore/communities">Browse communities</RouterLink></div>
  </div>
  <div class="start rv" id="start" aria-label="Getting started checklist">
    <div class="h">// getting started</div>
    <div class="st"><i></i>create an account<small>pending</small></div>
    <div class="st"><i></i>join fpt-algo-club<small>pending</small></div>
    <div class="st"><i></i>submit two-sum<small>pending</small></div>
  </div>
</section>

<SiteFooter />
</main>
</div>
</template>

<style src="./LandingPage.css"></style>
