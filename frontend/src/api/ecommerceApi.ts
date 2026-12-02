import axios from 'axios';

export type Product = {
    id: number;
    name: string;
    description?: string;
    price: number;
    stock: number;
    imageUrl?: string;
};

export type User = {
    id: number;
    name: string;
    email: string;
};

export type CartItem = {
    id: number;
    productId: number;
    productName: string;
    imageUrl?: string;
    quantity: number;
    price: number;
};

export type Cart = {
    id: number;
    userId: number;
    items: CartItem[];
    total: number;
};

export type OrderItem = {
    id: number;
    orderId: number;
    productId: number;
    productName: string;
    imageUrl?: string;
    quantity: number;
    price: number;
};

export type Order = {
    id: number;
    userId: number;
    createdAt: string;
    status: string;
    items: OrderItem[];
    total: number;
};

export type AuthenticatedUser = {
    id: number;
    username: string;
    name?: string;
};

export type RegisterUserRequest = {
    name: string;
    email: string;
    password: string;
};

const api = axios.create({
    baseURL: import.meta.env.VITE_API_URL ?? '/api',
    timeout: 90000,
    withCredentials: false,
    xsrfCookieName: 'XSRF-TOKEN',
    xsrfHeaderName: 'X-XSRF-TOKEN',
});

const accountApi = axios.create({ ...api.defaults, baseURL: import.meta.env.VITE_ACCOUNT_API_URL || api.defaults.baseURL });
const catalogApi = axios.create({ ...api.defaults, baseURL: import.meta.env.VITE_CATALOG_API_URL || api.defaults.baseURL });
const orderApi = axios.create({ ...api.defaults, baseURL: import.meta.env.VITE_ORDER_API_URL || api.defaults.baseURL });
const authenticatedClients = [accountApi, orderApi];

const authStorageKey = 'ecommerceShopAuth';
const userStorageKey = 'ecommerceShopUser';
// Remove credentials persisted by older versions; sign in once per browser tab.
localStorage.removeItem(authStorageKey);
localStorage.removeItem(userStorageKey);
let currentAuthHeader = getStoredValue(authStorageKey);

function getStoredValue(key: string) {
    return sessionStorage.getItem(key);
}

function setCurrentAuthHeader(authHeader: string | null) {
    currentAuthHeader = authHeader;

    if (authHeader) {
        for (const client of authenticatedClients) client.defaults.headers.common.Authorization = authHeader;
    } else {
        for (const client of authenticatedClients) delete client.defaults.headers.common.Authorization;
    }
}

function getAuthHeaders() {
    const authHeader = currentAuthHeader ?? getStoredValue(authStorageKey);
    return authHeader ? { Authorization: authHeader } : {};
}

setCurrentAuthHeader(currentAuthHeader);

for (const client of authenticatedClients) client.interceptors.request.use((config) => {
    const authHeader = currentAuthHeader ?? getStoredValue(authStorageKey);

    if (authHeader) {
        if (typeof config.headers.set === 'function') {
            config.headers.set('Authorization', authHeader);
        } else {
            config.headers.Authorization = authHeader;
        }
    }

    return config;
});

export function hasStoredAuth() {
    return Boolean(getStoredValue(authStorageKey));
}

export function getStoredUser() {
    const storedUser = getStoredValue(userStorageKey);
    try { return storedUser ? JSON.parse(storedUser) as AuthenticatedUser : null; } catch { return null; }
}

export function clearAuth() {
    sessionStorage.removeItem(authStorageKey);
    sessionStorage.removeItem(userStorageKey);
    localStorage.removeItem(authStorageKey);
    localStorage.removeItem(userStorageKey);
    setCurrentAuthHeader(null);
}

export async function getAuthenticatedUser() {
    const response = await accountApi.get<AuthenticatedUser>('/auth/me');
    sessionStorage.setItem(userStorageKey, JSON.stringify(response.data));
    return response.data;
}

export async function authenticate(username: string, password: string) {
    const authHeader = `Basic ${btoa(`${username}:${password}`)}`;
    sessionStorage.setItem(authStorageKey, authHeader);
    setCurrentAuthHeader(authHeader);

    try {
        return await getAuthenticatedUser();
    } catch (error) {
        clearAuth();
        throw error;
    }
}

export async function registerUser(request: RegisterUserRequest) {
    const response = await accountApi.post<User>('/public/users', request);
    return response.data;
}

export function getCurrentUserId() {
    const userId = Number(getStoredUser()?.id);

    if (!Number.isInteger(userId) || userId < 1) {
        throw new Error('Logged in user was not found in the database');
    }

    return userId;
}

export function getApiErrorMessage(error: unknown, fallback: string) {
    if (axios.isAxiosError(error)) {
        const status = error.response?.status;
        if (!status || status >= 500) return 'The demo service is waking up or temporarily unavailable. Please wait a minute and try again.';
        if (status === 401) return 'Please sign in again. Check your email and password.';
        if (status === 403) return 'You do not have permission to perform this action.';
        if (status === 404) return 'This item is no longer available. Refresh the page and try again.';
    }
    return fallback;
}

export function getApiErrorStatus(error: unknown) {
    return axios.isAxiosError(error) ? error.response?.status : undefined;
}

export async function updateCartItem(userId: number, productId: number, quantity: number) {
    const response = await orderApi.put<Cart>(`/users/${userId}/cart/items`, { productId, quantity }, { headers: getAuthHeaders() });
    return response.data;
}
export async function getProducts() {
    const response = await catalogApi.get<Product[]>('/public/products');
    return response.data;
}

export async function getCart(userId: number) {
    const response = await orderApi.get<Cart>(`/users/${userId}/cart`, {
        headers: getAuthHeaders(),
    });
    return response.data;
}

export async function addCartItem(userId: number, productId: number, quantity: number) {
    const response = await orderApi.post<Cart>(`/users/${userId}/cart/items`, {
        productId,
        quantity,
    }, {
        headers: getAuthHeaders(),
    });
    return response.data;
}

export async function removeCartItem(userId: number, productId: number) {
    const response = await orderApi.delete<Cart>(`/users/${userId}/cart/items/${productId}`, {
        headers: getAuthHeaders(),
    });
    return response.data;
}

export async function checkoutCart(userId: number) {
    const response = await orderApi.post<Order>(`/users/${userId}/checkout`, undefined, {
        headers: getAuthHeaders(),
    });
    return response.data;
}

export async function getOrders(userId: number) {
    const response = await orderApi.get<Order[]>(`/users/${userId}/orders`, {
        headers: getAuthHeaders(),
    });
    return response.data;
}

export async function deleteOrder(orderId: number) {
    await orderApi.delete(`/orders/${orderId}`, {
        headers: getAuthHeaders(),
    });
}

