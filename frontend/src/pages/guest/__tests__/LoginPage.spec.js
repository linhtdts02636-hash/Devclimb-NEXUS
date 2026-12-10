// @vitest-environment jsdom
import { flushPromises, mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { reactive } from 'vue'

const routerMock = vi.hoisted(() => ({ push: vi.fn() }))
const serviceMock = vi.hoisted(() => ({
  resendVerificationEmail: vi.fn(),
  sendPasswordReset: vi.fn(),
  signInWithEmail: vi.fn(),
  signInWithSocialProvider: vi.fn(),
  signUpWithEmail: vi.fn(),
}))
const authStoreMock = vi.hoisted(() => ({ current: null }))

vi.mock('vue-router', () => ({ useRouter: () => routerMock }))
vi.mock('../../../features/auth/authService', () => serviceMock)
vi.mock('../../../features/auth/rememberMePreference', () => ({
  loadRememberMePreference: () => true,
  saveRememberMePreference: vi.fn(),
}))
vi.mock('../../../stores/authStore', () => ({ useAuthStore: () => authStoreMock.current }))

import LoginPage from '../LoginPage.vue'

const stubs = { GuestNavbar: true, AuthShowcase: true }

function firebaseError(code) {
  return Object.assign(new Error(code), { code })
}

async function fillAndSubmit(wrapper, { email, password }) {
  await wrapper.find('input[type="email"]').setValue(email)
  await wrapper.find('input[type="password"]').setValue(password)
  await wrapper.find('form').trigger('submit')
  await flushPromises()
}

describe('LoginPage (KH-UI-03)', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    authStoreMock.current = reactive({
      status: 'signedOut',
      pendingVerificationEmail: '',
      resolveSession: vi.fn().mockImplementation(async () => {
        authStoreMock.current.status = 'authenticated'
      }),
      confirmEmailVerified: vi.fn(),
      logout: vi.fn(),
    })
  })

  const mountPage = () => mount(LoginPage, { global: { stubs } })

  it('starts on the log in tab', () => {
    const wrapper = mountPage()

    expect(wrapper.find('h1').text()).toBe('Log in to DevClimb')
    expect(wrapper.find('[role="tab"][aria-selected="true"]').text()).toBe('Log in')
  })

  it('blocks submission and shows messages when the fields are empty', async () => {
    const wrapper = mountPage()

    await wrapper.find('form').trigger('submit')
    await flushPromises()

    expect(serviceMock.signInWithEmail).not.toHaveBeenCalled()
    expect(wrapper.text()).toContain('Enter your email address.')
    expect(wrapper.text()).toContain('Enter your password.')
  })

  it('rejects an email without @ and a domain', async () => {
    const wrapper = mountPage()

    await fillAndSubmit(wrapper, { email: 'not-an-email', password: 'secret123' })

    expect(serviceMock.signInWithEmail).not.toHaveBeenCalled()
    expect(wrapper.text()).toContain('Email address must include @ and a domain')
  })

  it('signs in with trimmed credentials and the remember-me choice, then goes home', async () => {
    serviceMock.signInWithEmail.mockResolvedValue()
    const wrapper = mountPage()

    await fillAndSubmit(wrapper, { email: ' me@example.com ', password: 'secret123' })

    expect(serviceMock.signInWithEmail).toHaveBeenCalledWith({
      email: 'me@example.com',
      password: 'secret123',
      rememberMe: true,
    })
    expect(authStoreMock.current.resolveSession).toHaveBeenCalledTimes(1)
    expect(routerMock.push).toHaveBeenCalledWith('/')
  })

  it.each([
    ['auth/invalid-credential', 'Email or password is incorrect'],
    ['auth/wrong-password', 'Email or password is incorrect'],
    ['auth/user-not-found', 'Email or password is incorrect'],
    ['auth/too-many-requests', 'Too many attempts'],
    ['auth/network-request-failed', 'Could not reach the server'],
    ['auth/user-disabled', 'This account has been disabled.'],
  ])('shows the Firebase error %s above the form', async (code, expectedText) => {
    serviceMock.signInWithEmail.mockRejectedValue(firebaseError(code))
    const wrapper = mountPage()

    await fillAndSubmit(wrapper, { email: 'me@example.com', password: 'secret123' })

    expect(wrapper.find('.form-error').text()).toContain(expectedText)
    expect(routerMock.push).not.toHaveBeenCalled()
  })

  it('shows an unknown Firebase error as a generic message', async () => {
    serviceMock.signInWithEmail.mockRejectedValue(firebaseError('auth/something-new'))
    const wrapper = mountPage()

    await fillAndSubmit(wrapper, { email: 'me@example.com', password: 'secret123' })

    expect(wrapper.find('.form-error').text()).toContain('Something went wrong')
  })

  it('prefers the message sent by the backend when the session call fails', async () => {
    serviceMock.signInWithEmail.mockRejectedValue({ response: { data: { message: 'This account has been disabled.' } } })
    const wrapper = mountPage()

    await fillAndSubmit(wrapper, { email: 'me@example.com', password: 'secret123' })

    expect(wrapper.find('.form-error').text()).toBe('This account has been disabled.')
  })

  it('stays silent when the user simply closes the social sign-in popup', async () => {
    serviceMock.signInWithSocialProvider.mockRejectedValue(firebaseError('auth/popup-closed-by-user'))
    const wrapper = mountPage()

    await wrapper.findAll('.social-buttons button')[0].trigger('click')
    await flushPromises()

    expect(wrapper.find('.form-error').exists()).toBe(false)
  })

  it('signs in with Google or GitHub through the social buttons', async () => {
    serviceMock.signInWithSocialProvider.mockResolvedValue()
    const wrapper = mountPage()

    await wrapper.findAll('.social-buttons button')[1].trigger('click')
    await flushPromises()

    expect(serviceMock.signInWithSocialProvider).toHaveBeenCalledWith({ socialProvider: 'github', rememberMe: true })
    expect(routerMock.push).toHaveBeenCalledWith('/')
  })

  it('disables the submit button while a sign-in is running', async () => {
    let finish
    serviceMock.signInWithEmail.mockReturnValue(new Promise((resolve) => (finish = resolve)))
    const wrapper = mountPage()

    await fillAndSubmit(wrapper, { email: 'me@example.com', password: 'secret123' })
    expect(wrapper.find('button[type="submit"]').attributes('disabled')).toBeDefined()

    finish()
    await flushPromises()
    expect(wrapper.find('button[type="submit"]').attributes('disabled')).toBeUndefined()
  })

  describe('sign up', () => {
    async function openSignUp(wrapper) {
      await wrapper.findAll('[role="tab"]')[1].trigger('click')
    }

    it('requires a display name, a strong password and a matching confirmation', async () => {
      const wrapper = mountPage()
      await openSignUp(wrapper)

      await wrapper.find('input[type="email"]').setValue('me@example.com')
      const [password, confirmation] = wrapper.findAll('input[type="password"]')
      await password.setValue('short')
      await confirmation.setValue('different')
      await wrapper.find('form').trigger('submit')
      await flushPromises()

      expect(serviceMock.signUpWithEmail).not.toHaveBeenCalled()
      expect(wrapper.text()).toContain('Enter a display name.')
      expect(wrapper.text()).toContain('Use at least')
      expect(wrapper.text()).toContain('Passwords do not match.')
    })

    it('creates the account with the entered values', async () => {
      serviceMock.signUpWithEmail.mockResolvedValue()
      const wrapper = mountPage()
      await openSignUp(wrapper)

      await wrapper.findAll('input')[0].setValue('New Climber')
      await wrapper.find('input[type="email"]').setValue('new@example.com')
      const [password, confirmation] = wrapper.findAll('input[type="password"]')
      await password.setValue('long-enough-1')
      await confirmation.setValue('long-enough-1')
      await wrapper.find('form').trigger('submit')
      await flushPromises()

      expect(serviceMock.signUpWithEmail).toHaveBeenCalledWith({
        displayName: 'New Climber',
        email: 'new@example.com',
        password: 'long-enough-1',
        rememberMe: true,
      })
    })

    it('shows an already-used email under the email field instead of above the form', async () => {
      serviceMock.signUpWithEmail.mockRejectedValue(firebaseError('auth/email-already-in-use'))
      const wrapper = mountPage()
      await openSignUp(wrapper)

      await wrapper.findAll('input')[0].setValue('New Climber')
      await wrapper.find('input[type="email"]').setValue('new@example.com')
      const [password, confirmation] = wrapper.findAll('input[type="password"]')
      await password.setValue('long-enough-1')
      await confirmation.setValue('long-enough-1')
      await wrapper.find('form').trigger('submit')
      await flushPromises()

      expect(wrapper.text()).toContain('An account with this email already exists.')
      expect(wrapper.find('.form-error').exists()).toBe(false)
    })
  })

  it('switches to the password reset form and sends the reset email', async () => {
    serviceMock.sendPasswordReset.mockResolvedValue()
    const wrapper = mountPage()

    await wrapper.find('.text-button').trigger('click')
    expect(wrapper.find('h1').text()).toBe('Reset your password')
    await wrapper.find('input[type="email"]').setValue('me@example.com')
    await wrapper.find('form').trigger('submit')
    await flushPromises()

    expect(serviceMock.sendPasswordReset).toHaveBeenCalledWith('me@example.com')
  })

  it('shows the verify-email panel when the account still needs verification', () => {
    authStoreMock.current.status = 'needsEmailVerification'
    authStoreMock.current.pendingVerificationEmail = 'me@example.com'
    const wrapper = mountPage()

    expect(wrapper.find('h1').text()).toBe('Verify your email')
    expect(wrapper.text()).toContain('me@example.com')
  })
})
