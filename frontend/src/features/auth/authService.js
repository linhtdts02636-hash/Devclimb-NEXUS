import {
  browserLocalPersistence,
  browserSessionPersistence,
  createUserWithEmailAndPassword,
  EmailAuthProvider,
  GithubAuthProvider,
  GoogleAuthProvider,
  reauthenticateWithCredential,
  sendEmailVerification,
  sendPasswordResetEmail,
  setPersistence,
  signInWithEmailAndPassword,
  signInWithPopup,
  signOut,
  updatePassword,
  updateProfile,
} from 'firebase/auth'
import { auth } from '../../config/firebase'

const PASSWORD_PROVIDER_ID = 'password'

// socialProvider là 'google' hoặc 'github'
function createSocialAuthProvider(socialProvider) {
  if (socialProvider === 'google') {
    return new GoogleAuthProvider()
  }
  const githubProvider = new GithubAuthProvider()
  githubProvider.addScope('user:email')
  return githubProvider
}

function applyPersistence(rememberMe) {
  return setPersistence(auth, rememberMe ? browserLocalPersistence : browserSessionPersistence)
}

export async function signInWithEmail({ email, password, rememberMe }) {
  await applyPersistence(rememberMe)
  await signInWithEmailAndPassword(auth, email, password)
}

export async function signUpWithEmail({ displayName, email, password, rememberMe }) {
  await applyPersistence(rememberMe)
  const credential = await createUserWithEmailAndPassword(auth, email, password)
  await updateProfile(credential.user, { displayName })
  await sendEmailVerification(credential.user)
}

export async function signInWithSocialProvider({ socialProvider, rememberMe }) {
  await applyPersistence(rememberMe)
  await signInWithPopup(auth, createSocialAuthProvider(socialProvider))
}

export function resendVerificationEmail() {
  return sendEmailVerification(auth.currentUser)
}

export function sendPasswordReset(email) {
  return sendPasswordResetEmail(auth, email)
}

export function signOutCurrentUser() {
  return signOut(auth)
}

export function requiresEmailVerification(firebaseUser) {
  const usesPassword = firebaseUser.providerData.some((provider) => provider.providerId === PASSWORD_PROVIDER_ID)
  return usesPassword && !firebaseUser.emailVerified
}

export function hasPasswordProvider(firebaseUser = auth.currentUser) {
  return Boolean(firebaseUser?.providerData?.some((provider) => provider.providerId === PASSWORD_PROVIDER_ID))
}

export async function changePassword({ currentPassword, newPassword }) {
  const firebaseUser = auth.currentUser
  if (!firebaseUser?.email) {
    throw new Error('No authenticated email account found.')
  }
  const credential = EmailAuthProvider.credential(firebaseUser.email, currentPassword)
  await reauthenticateWithCredential(firebaseUser, credential)
  await updatePassword(firebaseUser, newPassword)
}
