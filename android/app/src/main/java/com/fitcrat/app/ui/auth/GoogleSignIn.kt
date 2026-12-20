package com.fitcrat.app.ui.auth

import com.fitcrat.app.i18n.tr
import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException

sealed interface GoogleResult {
    data class Token(val idToken: String) : GoogleResult
    data object Cancelled : GoogleResult
    data class Error(val message: String) : GoogleResult
}

/** Pede ao Google (Credential Manager) um id_token para o servidor validar. [activityContext] precisa ser uma Activity. */
object GoogleSignIn {
    suspend fun requestIdToken(activityContext: Context, webClientId: String): GoogleResult = try {
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(GetSignInWithGoogleOption.Builder(webClientId).build())
            .build()
        val cred = CredentialManager.create(activityContext).getCredential(activityContext, request).credential
        if (cred is CustomCredential && cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            GoogleResult.Token(GoogleIdTokenCredential.createFrom(cred.data).idToken)
        } else GoogleResult.Error(tr("Resposta inesperada do Google."))
    } catch (e: GetCredentialCancellationException) {
        // "[16]" não é a pessoa desistindo: o Google recusou (ex.: assinatura do app não cadastrada)
        if (e.message?.contains("[16]") == true) GoogleResult.Error(tr("O Google não autorizou o login neste app. Tente de novo mais tarde."))
        else GoogleResult.Cancelled
    } catch (_: NoCredentialException) {
        GoogleResult.Error(tr("Nenhuma conta Google encontrada neste aparelho."))
    } catch (_: GoogleIdTokenParsingException) {
        GoogleResult.Error(tr("Não foi possível ler a resposta do Google."))
    } catch (e: GetCredentialException) {
        android.util.Log.w("GoogleSignIn", "falhou: ${e.type}", e)
        GoogleResult.Error(tr("Não foi possível entrar com o Google. Tente de novo."))
    }
}
