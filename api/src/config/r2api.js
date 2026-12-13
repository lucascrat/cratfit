/**
 * Cloudflare R2 pela API S3 (chave de acesso + chave secreta de um token R2).
 *
 * Tudo vai para UM bucket (R2_BUCKET), separado por pastas (avatars/, posts/,
 * meals/, videos/...). O link devolvido é:
 *   - R2_PUBLIC_URL/<chave>, se o bucket tiver endereço público (r2.dev ou domínio próprio);
 *   - senão MEDIA_BASE_URL/<chave>: a própria API entrega o arquivo (routes/media.js).
 */
const { S3Client, PutObjectCommand, DeleteObjectCommand, GetObjectCommand } = require('@aws-sdk/client-s3');

const trim = (s) => (s || '').replace(/\/+$/, '');

const getR2Config = () => ({
    accountId: process.env.R2_ACCOUNT_ID,
    accessKeyId: process.env.R2_ACCESS_KEY_ID,
    secretAccessKey: process.env.R2_SECRET_ACCESS_KEY,
    bucket: process.env.R2_BUCKET || process.env.R2_BUCKET_NAME,
    publicUrl: trim(process.env.R2_PUBLIC_URL),
    mediaBaseUrl: trim(process.env.MEDIA_BASE_URL),
});

const isConfigured = () => {
    const c = getR2Config();
    return Boolean(c.accountId && c.accessKeyId && c.secretAccessKey && c.bucket && (c.publicUrl || c.mediaBaseUrl));
};

let cached = null;
const client = () => {
    const c = getR2Config();
    const sig = `${c.accountId}|${c.accessKeyId}`;
    if (!cached || cached.sig !== sig) {
        cached = {
            sig,
            s3: new S3Client({
                region: 'auto',
                endpoint: `https://${c.accountId}.r2.cloudflarestorage.com`,
                credentials: { accessKeyId: c.accessKeyId, secretAccessKey: c.secretAccessKey },
            }),
        };
    }
    return cached.s3;
};

// Cada segmento da chave é codificado no link, as barras das pastas ficam.
const encodeKey = (key) => key.split('/').map(encodeURIComponent).join('/');

const putObject = async (key, buffer, contentType) => {
    if (!isConfigured()) throw new Error('R2 not configured');
    await client().send(new PutObjectCommand({
        Bucket: getR2Config().bucket,
        Key: key,
        Body: buffer,
        ContentType: contentType || 'application/octet-stream',
        CacheControl: 'public, max-age=31536000, immutable', // chaves são únicas: nunca mudam
    }));
    return true;
};

const deleteObject = async (key) => {
    if (!isConfigured()) return false;
    await client().send(new DeleteObjectCommand({ Bucket: getR2Config().bucket, Key: key }));
    return true;
};

/** Lê um objeto (com Range opcional, para vídeo). Devolve a resposta do S3 (Body é um stream). */
const getObject = async (key, range) => {
    if (!isConfigured()) throw new Error('R2 not configured');
    return client().send(new GetObjectCommand({ Bucket: getR2Config().bucket, Key: key, Range: range || undefined }));
};

const baseUrl = () => {
    const c = getR2Config();
    return c.publicUrl || c.mediaBaseUrl || null;
};

const getPublicUrl = (key) => {
    const base = baseUrl();
    return base ? `${base}/${encodeKey(key)}` : null;
};

/** Chave do objeto a partir de um link nosso (público ou da API), para apagar o arquivo. */
const keyFromPublicUrl = (url) => {
    if (typeof url !== 'string') return null;
    const c = getR2Config();
    for (const base of [c.publicUrl, c.mediaBaseUrl]) {
        if (base && url.startsWith(base + '/')) {
            return url.slice(base.length + 1).split('/').map(decodeURIComponent).join('/');
        }
    }
    return null;
};

/** Apaga todos os objetos de uma pasta (usado ao excluir a conta). */
const deletePrefix = async (prefix, ListCommand) => {
    if (!isConfigured()) return;
    let token;
    do {
        const page = await client().send(new ListCommand({ Bucket: getR2Config().bucket, Prefix: prefix, ContinuationToken: token }));
        for (const obj of page.Contents || []) await deleteObject(obj.Key);
        token = page.IsTruncated ? page.NextContinuationToken : undefined;
    } while (token);
};

module.exports = { deletePrefix, putObject, deleteObject, getObject, getPublicUrl, keyFromPublicUrl, isConfigured, encodeKey };
